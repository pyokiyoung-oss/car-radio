package com.carradio;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.util.Log;
import android.view.Surface;
import java.util.*;

/** 화면이 꺼지거나 내비로 넘어가도 계속 재생하는 서비스. 끊기면 스스로 다시 연결한다. */
public class PlayerService extends Service implements AudioManager.OnAudioFocusChangeListener {
    static final String SLEEP = "sleep", VIDEO = "video", AUDIO = "audio", PLAY = "play", STOP = "stop", TOGGLE = "toggle", NEXT = "next", PREV = "prev";
    static final String TAG = "CarRadio";
    static volatile String status = "stopped", current = "";
    static volatile Runnable listener;
    static volatile String notice = "";
    static volatile boolean video;
    static volatile int videoW = 16, videoH = 9;
    private static PlayerService self;
    private static Surface surface;

    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioManager am;
    private MediaSession session;
    private MediaPlayer mp;
    private List<Station> all;
    private int gen, attempts;
    private boolean want;
    private boolean ducked;
    private Object focusRequest;

    private final Runnable retry = new Runnable() { public void run() { if (want) connect(); } };
    private final Runnable stalled = new Runnable() { public void run() { scheduleRetry("stalled"); } };
    private final Runnable settled = new Runnable() { public void run() { attempts = 0; } };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        try { all = Station.parse(Station.json(this)); } catch (Exception e) { throw new RuntimeException(e); }
        if (current.isEmpty()) current = Station.prefs(this).getString("last", all.get(0).id);
        session = new MediaSession(this, TAG);
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { play(current); }
            @Override public void onPause() { stopPlayback(); }
            @Override public void onStop() { stopPlayback(); }
            @Override public void onSkipToNext() { step(1); }
            @Override public void onSkipToPrevious() { step(-1); }
        }, h);
        session.setActive(true);
        self = this;
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    /** 이어폰이나 블루투스가 빠지면 폰 스피커로 크게 울리지 않게 멈춘다. */
    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (want) stopPlayback(); }
    };

    /** 화면이 준비되거나(Surface) 사라질 때(null) 액티비티가 부른다. */
    static void attach(Surface s) {
        surface = s;
        if (self != null && self.mp != null && video) try { self.mp.setSurface(s); } catch (IllegalStateException e) { Log.w(TAG, "surface", e); }
    }

    /** 앱이 화면에서 사라지면 영상만 끄고 소리는 잇는다. */
    static void leaveVideo() { if (self != null && video) self.setVideo(false); }

    private void setVideo(boolean on) {
        if (on && station().video.isEmpty()) return;
        if (video == on && want) return;
        video = on; notice = "";
        if (want) { attempts = 0; connect(); }   // 이미 재생 중이면 다른 앱(내비·유튜브)의 소리 권한을 뺏지 않는다
        else if (on) play(current);
        else set("stopped");
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        String a = i == null ? null : i.getAction();
        if (PLAY.equals(a)) { String id = i.getStringExtra("id"); play(id == null ? current : id); }
        else if (STOP.equals(a)) stopPlayback();
        else if (TOGGLE.equals(a)) { if (want) stopPlayback(); else play(current); }
        else if (SLEEP.equals(a)) setSleep(i.getIntExtra("min", 0));
        else if (VIDEO.equals(a)) setVideo(true);
        else if (AUDIO.equals(a)) setVideo(false);
        else if (NEXT.equals(a)) step(1);
        else if (PREV.equals(a)) step(-1);
        return START_NOT_STICKY;
    }

    private Station station() {
        for (Station s : all) if (s.id.equals(current)) return s;
        return all.get(0);
    }

    private void step(int d) {
        play(Station.step(Station.ordered(all, Station.prefs(this).getString("order", "")), current, d).id);
    }

    @SuppressWarnings("deprecation")
    private void play(String id) {
        if (!id.equals(current)) notice = "";
        current = id;
        if (station().video.isEmpty()) video = false;
        Station.prefs(this).edit().putString("last", id).apply();
        want = true; slept = false; attempts = 0; ducked = false; h.removeCallbacks(duckTick);
        if (!requestFocus()) {
            stopPlayback();
            return;
        }
        connect();
    }

    private void connect() {
        if (sleepAt > 0 && sleepLeft() == 0) { slept = true; stopPlayback(); return; }   // 끊긴 사이 예약 시간이 지났으면 다시 켜지 않는다
        release();
        final int g = ++gen;
        final Station s = station();
        final boolean v = video;
        set(attempts == 0 ? "connecting" : "retrying");
        new Thread("resolve") { @Override public void run() {
            String url = null;
            boolean off = false;
            try { url = v ? s.resolveVideo() : s.resolve(); }
            catch (Station.OffAir e) { off = true; } catch (Exception e) { Log.w(TAG, s.id, e); }
            final String u = url;
            final boolean offAir = off;
            h.post(new Runnable() { public void run() {
                if (g != gen || !want) return;
                if (offAir) audioOnly("지금은 영상이 없는 시간이에요");
                else if (u == null) scheduleRetry("resolve"); else open(u, g);
            }});
        }}.start();
    }

    /** 영상을 포기하고 같은 채널을 소리로 잇는다. */
    private void audioOnly(String why) {
        video = false; notice = why; attempts = 0;
        connect();
    }

    @SuppressWarnings("deprecation")
    private void open(String url, final int g) {
        try {
            mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            Map<String, String> head = new HashMap<String, String>();
            head.put("User-Agent", Station.UA);
            mp.setDataSource(this, Uri.parse(url), head);
            if (video && surface != null && surface.isValid()) mp.setSurface(surface);
            mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() { public void onVideoSizeChanged(MediaPlayer p, int w, int e) {
                if (g != gen || w <= 0 || e <= 0) return;
                videoW = w; videoH = e;
                if (listener != null) listener.run();
            }});
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer p) {
                if (g != gen) return;
                h.removeCallbacks(stalled);
                applyVolume();
                p.start();
                set("playing");
                h.postDelayed(settled, 15000);
            }});
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer p, int w, int e) {
                if (g == gen) scheduleRetry("error " + w + "/" + e);
                return true;
            }});
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { public void onCompletion(MediaPlayer p) {
                if (g == gen) scheduleRetry("ended");
            }});
            mp.setOnInfoListener(new MediaPlayer.OnInfoListener() { public boolean onInfo(MediaPlayer p, int w, int e) {
                if (g != gen) return false;
                if (w == MediaPlayer.MEDIA_INFO_BUFFERING_START) { h.removeCallbacks(stalled); h.postDelayed(stalled, 12000); }
                if (w == MediaPlayer.MEDIA_INFO_BUFFERING_END) h.removeCallbacks(stalled);
                return false;
            }});
            h.postDelayed(stalled, 20000);
            mp.prepareAsync();
        } catch (Exception e) { Log.w(TAG, "open", e); scheduleRetry("open"); }
    }

    private void scheduleRetry(String why) {
        Log.i(TAG, "retry: " + why);
        release();
        gen++;
        if (!want) return;
        long wait = Math.min(30, 2L << Math.min(attempts, 4)) * 1000;
        attempts++;
        if (video && attempts >= 3) { audioOnly("영상 연결이 안 돼서 소리만 나와요"); return; }
        set(attempts >= 3 ? "offline" : "retrying");
        h.postDelayed(retry, wait);
    }

    private void release() {
        h.removeCallbacks(retry); h.removeCallbacks(stalled); h.removeCallbacks(settled);
        if (mp != null) { MediaPlayer p = mp; mp = null; p.reset(); p.release(); }
    }

    @SuppressWarnings("deprecation")
    private void stopPlayback() {
        want = false; video = false; gen++;
        sleepAt = 0; h.removeCallbacks(sleepTick);
        release();
        abandonFocus();
        set("stopped");
    }

    @Override public void onAudioFocusChange(int f) {
        if (!want) return;
        if (f == AudioManager.AUDIOFOCUS_LOSS) stopPlayback();
        // 내비 안내: 연결을 끊지 않고 설정한 만큼만 낮춘다. 통화 중에는 무음.
        else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) duck();
        else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) duck();
        else if (f == AudioManager.AUDIOFOCUS_GAIN) { ducked = false; h.removeCallbacks(duckTick); applyVolume(); }
    }

    private final Runnable duckTick = new Runnable() { public void run() {
        if (!ducked) return;
        applyVolume();              // 통화 시작이나 설정 변경을 바로 반영
        h.postDelayed(this, 500);
    }};

    private void duck() { ducked = true; h.removeCallbacks(duckTick); duckTick.run(); }

    private void applyVolume() {
        if (mp == null) return;
        float v = 1f;
        if (ducked) v = am.getMode() == AudioManager.MODE_NORMAL
                ? Integer.parseInt(Station.prefs(this).getString("duck", "20")) / 100f : 0f;
        if (sleepAt > 0) v *= Math.min(1f, (sleepAt - SystemClock.elapsedRealtime()) / 30000f);   // 마지막 30초 동안 서서히
        v = Math.max(0f, v);
        mp.setVolume(v, v);
    }

    /** 취침 예약. sleepAt은 꺼질 시각(부팅 후 밀리초), 0이면 없음. slept는 예약으로 꺼진 뒤 다시 틀 때까지 true. */
    static volatile long sleepAt;
    static volatile int sleepTotal;   // 예약한 전체 초
    static volatile boolean slept;

    static int sleepLeft() {
        long at = sleepAt;
        return at == 0 ? 0 : (int) Math.max(0, (at - SystemClock.elapsedRealtime() + 999) / 1000);
    }

    private void setSleep(int min) {
        h.removeCallbacks(sleepTick);
        sleepTotal = min * 60;
        sleepAt = min > 0 ? SystemClock.elapsedRealtime() + min * 60000L : 0;
        if (min > 0 && !want) play(current);
        applyVolume();
        if (min > 0) sleepTick.run();
        Runnable l = listener;
        if (l != null) l.run();
    }

    private final Runnable sleepTick = new Runnable() { public void run() {
        if (sleepAt == 0) return;
        long left = sleepAt - SystemClock.elapsedRealtime();
        if (left <= 0) { slept = true; stopPlayback(); return; }
        if (left <= 31000) applyVolume();
        h.postDelayed(this, left <= 31000 ? 500 : Math.min(10000, left - 30000));
    }};

    /** 안드로이드 8부터는 시스템이 멋대로 20%로 낮추므로, 직접 조절하겠다고 알려야 옵션이 먹는다. (리플렉션: API 23 SDK) */
    @SuppressWarnings("deprecation")
    private boolean requestFocus() {
        if (Build.VERSION.SDK_INT >= 26) try {
            Class<?> rc = Class.forName("android.media.AudioFocusRequest");
            if (focusRequest == null) {
                Class<?> bc = Class.forName("android.media.AudioFocusRequest$Builder");
                Object b = bc.getConstructor(int.class).newInstance(AudioManager.AUDIOFOCUS_GAIN);
                bc.getMethod("setAudioAttributes", AudioAttributes.class).invoke(b, new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                bc.getMethod("setWillPauseWhenDucked", boolean.class).invoke(b, true);
                bc.getMethod("setOnAudioFocusChangeListener", AudioManager.OnAudioFocusChangeListener.class, Handler.class).invoke(b, this, h);
                focusRequest = bc.getMethod("build").invoke(b);
            }
            return (Integer) AudioManager.class.getMethod("requestAudioFocus", rc).invoke(am, focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Exception e) { Log.w(TAG, "focus", e); focusRequest = null; }
        return am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void abandonFocus() {
        ducked = false; h.removeCallbacks(duckTick);
        if (focusRequest != null) try {
            AudioManager.class.getMethod("abandonAudioFocusRequest", Class.forName("android.media.AudioFocusRequest")).invoke(am, focusRequest);
            return;
        } catch (Exception e) { Log.w(TAG, "focus", e); }
        am.abandonAudioFocus(this);
    }

    private void set(String s) {
        status = s;
        Station st = station();
        String title = st.org + " " + st.name;
        int ps = s.equals("playing") ? PlaybackState.STATE_PLAYING : s.equals("stopped") ? PlaybackState.STATE_STOPPED
                : s.equals("paused") ? PlaybackState.STATE_PAUSED : PlaybackState.STATE_BUFFERING;
        session.setPlaybackState(new PlaybackState.Builder().setState(ps, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS).build());
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "카 라디오").build());
        if (want) startForeground(1, notification(title));
        else stopForeground(true);
        Runnable l = listener;
        if (l != null) l.run();
    }

    private PendingIntent action(String a, int code) {
        return PendingIntent.getService(this, code, new Intent(this, PlayerService.class).setAction(a),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @SuppressWarnings("deprecation")
    private Notification notification(String title) {
        Notification.Builder b = new Notification.Builder(this).setSmallIcon(R.drawable.note).setContentTitle(title)
                .setContentText("카 라디오").setOngoing(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(android.R.drawable.ic_media_previous, "이전", action(PREV, 1))
                .addAction(android.R.drawable.ic_media_pause, "정지", action(STOP, 2))
                .addAction(android.R.drawable.ic_media_next, "다음", action(NEXT, 3))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        if (Build.VERSION.SDK_INT >= 26) try { // API 26의 알림 채널 (API 23 SDK로 컴파일하므로 리플렉션)
            Class<?> cc = Class.forName("android.app.NotificationChannel");
            Object ch = cc.getConstructor(String.class, CharSequence.class, int.class).newInstance("play", "재생", 2);
            NotificationManager.class.getMethod("createNotificationChannel", cc).invoke(getSystemService(NOTIFICATION_SERVICE), ch);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "play");
        } catch (Exception e) { Log.w(TAG, "channel", e); }
        return b.build();
    }

    @Override public void onDestroy() {
        self = null; video = false; sleepAt = 0; h.removeCallbacks(sleepTick);
        unregisterReceiver(noisy);
        want = false; gen++; release();
        abandonFocus();
        session.release();
        status = "stopped";
        super.onDestroy();
    }
}
