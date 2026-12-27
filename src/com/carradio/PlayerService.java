package com.carradio;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.browse.MediaBrowser;
import android.media.session.*;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.*;
import android.service.media.MediaBrowserService;
import android.util.Log;
import android.view.Surface;
import java.util.*;

/** 화면이 꺼지거나 내비로 넘어가도 계속 재생하는 서비스. 끊기면 스스로 다시 연결한다. */
public class PlayerService extends MediaBrowserService implements AudioManager.OnAudioFocusChangeListener {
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
    private boolean focused;      // 소리 권한을 갖고 있는가 (안내 음성에 잠시 빌려준 동안에도 true)
    static volatile boolean handoff;   // 사용자가 유튜브로 넘어갔다. 이때는 소리를 되찾지 않는다
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;
    private Object focusRequest;

    private final Runnable retry = new Runnable() { public void run() { if (want) connect(); } };
    private final Runnable stalled = new Runnable() { public void run() { scheduleRetry("stalled"); } };
    private final Runnable settled = new Runnable() { public void run() { attempts = 0; } };

    @Override public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        try { all = Station.parse(Station.json(this)); } catch (Exception e) { throw new RuntimeException(e); }
        if (current.isEmpty()) current = Station.prefs(this).getString("last", all.get(0).id);
        wake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "carradio:play");
        wake.setReferenceCounted(false);
        wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "carradio:play");
        wifi.setReferenceCounted(false);
        session = new MediaSession(this, TAG);
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { play(current); }
            @Override public void onPlayFromMediaId(String id, Bundle x) { playItem(id); }
            @Override public void onPlayFromSearch(String q, Bundle x) { search(q); }
            @Override public void onPause() { stopPlayback(); }
            @Override public void onStop() { stopPlayback(); }
            @Override public void onSkipToQueueItem(long i) { if (i >= 0 && i < all.size()) play(all.get((int) i).id); }
            @Override public void onCustomAction(String a, Bundle x) { if (FAV.equals(a)) toggleFav(); }
            @Override public void onSkipToNext() { step(1); }
            @Override public void onSkipToPrevious() { step(-1); }
        }, h);
        session.setActive(true);
        setSessionToken(session.getSessionToken());
        publish(status);
        self = this;
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    // ── 안드로이드 오토 ─────────────────────────────
    static final String ROOT = "root", HERE = "here", REGIONS = "regions", AREA = "r/", ITEM = "s/";
    private String area = "";      // 안드로이드 오토에서 다른 지역 목록을 보고 골랐으면 그 지역. 이전/다음이 그 목록을 돈다
    private boolean started;       // 화면이 연결만 한 상태(false)에서는 연결이 끊기면 서비스도 사라진다

    /** 목록은 누구나 볼 수 있는 방송사 이름뿐이라 연결하는 앱을 가리지 않는다. */
    @Override public BrowserRoot onGetRoot(String pkg, int uid, Bundle hints) {
        Bundle x = style(GRID, GRID);
        x.putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true);
        x.putBoolean("android.media.browse.SEARCH_SUPPORTED", false);
        return new BrowserRoot(ROOT, x);
    }

    static final int GRID = 2;   // 1 = 목록, 2 = 그림 격자

    private static Bundle style(int folders, int channels) {
        Bundle x = new Bundle();
        x.putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", folders);
        x.putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", channels);
        return x;
    }

    /** 지금 방송 이름을 아직 모르면 잠깐(최대 1.5초) 받아 보고 보낸다. 늦으면 이름 없이 먼저 보여 준다. */
    @Override public void onLoadChildren(final String parent, final Result<List<MediaBrowser.MediaItem>> r) {
        List<Station> ask = new ArrayList<Station>();
        for (Station s : stations(parent)) if (!OnAir.known(s)) ask.add(s);
        if (ask.isEmpty()) { r.sendResult(children(parent)); return; }
        r.detach();
        final int[] left = {ask.size()};
        final Runnable send = new Runnable() { public void run() {
            h.removeCallbacks(this);
            if (left[0] < 0) return;
            left[0] = -1;
            r.sendResult(children(parent));
        }};
        h.postDelayed(send, 1500);
        for (final Station s : ask) POOL.execute(new Runnable() { public void run() {
            OnAir.load(PlayerService.this, s);
            h.post(new Runnable() { public void run() { if (left[0] > 0 && --left[0] == 0) send.run(); } });
        }});
    }

    private static final java.util.concurrent.ExecutorService POOL = java.util.concurrent.Executors.newFixedThreadPool(6);

    private String region() { return Station.prefs(this).getString("region", Catalog.HOME); }
    private String favs() { return Station.prefs(this).getString("favs", ""); }
    private String colors() { return Art.colors(Station.prefs(this).getString("art", "")); }
    private List<Station> order() { return Catalog.order(all, favs(), region()); }

    private List<Station> stations(String parent) {
        return parent.equals(HERE) ? order()   // 폰 화면처럼 즐겨찾기 먼저, 그다음 내 지역
                : parent.startsWith(AREA) ? Catalog.local(all, parent.substring(AREA.length())) : new ArrayList<Station>();
    }

    private List<MediaBrowser.MediaItem> children(String parent) {
        List<MediaBrowser.MediaItem> out = new ArrayList<MediaBrowser.MediaItem>();
        if (parent.equals(ROOT)) {
            out.add(folder(HERE, region(), null, icon("tab_here"), null));
            out.add(folder(REGIONS, "다른 지역", null, icon("tab_regions"), null));
        } else if (parent.equals(REGIONS)) {
            for (String n : Catalog.grouped(all)) if (!n.equals(region()))
                out.add(folder(AREA + n, n, Catalog.local(all, n).size() + "개 채널", ArtProvider.uri(colors(), "r", n), Catalog.area(n)));
        } else {
            String from = parent.startsWith(AREA) ? parent.substring(AREA.length()) : "", in = from.isEmpty() ? region() : from;
            boolean split = !parent.equals(HERE) && !in.equals(Catalog.HOME);
            for (Station s : stations(parent)) out.add(new MediaBrowser.MediaItem(
                    describe(from, s, split ? s.region.equals(in) ? in + " 채널" : "서울 채널" : null), MediaBrowser.MediaItem.FLAG_PLAYABLE));
        }
        return out;
    }

    private static Uri icon(String name) { return Uri.parse("android.resource://com.carradio/drawable/" + name); }

    private static MediaBrowser.MediaItem folder(String id, String title, String sub, Uri icon, String group) {
        Bundle x = style(GRID, GRID);
        if (group != null) x.putString(GROUP, group);
        return new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId(id).setTitle(title).setSubtitle(sub).setIconUri(icon).setExtras(x).build(), MediaBrowser.MediaItem.FLAG_BROWSABLE);
    }

    static final String GROUP = "android.media.browse.CONTENT_STYLE_GROUP_TITLE_HINT";

    /** 그림에 주파수가 있으므로 아래 줄에는 지금 방송을 쓴다. 모르면 주파수. */
    private MediaDescription describe(String from, Station s, String group) {
        String on = OnAir.title(s), where = s.region.equals(from.isEmpty() ? region() : from) ? "" : Catalog.city(s) + " · ";
        Bundle x = new Bundle();
        if (group != null) x.putString(GROUP, group);
        return new MediaDescription.Builder().setMediaId(ITEM + from + "/" + s.id).setTitle((from.isEmpty() && isFav(s.id) ? "★ " : "") + s.org + " " + s.name)
                .setSubtitle(where + (on.isEmpty() ? s.freq + " MHz" : on)).setIconUri(ArtProvider.uri(colors(), "s", s.id)).setExtras(x).build();
    }

    // ── 재생 화면: 채널 목록 버튼, 즐겨찾기 별, 지금 방송 ──
    private String queued = "";

    /** 재생 화면에서 바로 여는 채널 목록. 이전/다음이 도는 순서와 같다. */
    private void queue() {
        List<Station> l = area.isEmpty() ? order() : Catalog.local(all, area);
        StringBuilder key = new StringBuilder(area + colors() + favs());
        for (Station s : l) key.append(s.id).append(OnAir.title(s)).append(' ');
        if (queued.equals(key.toString())) return;
        queued = key.toString();
        List<MediaSession.QueueItem> q = new ArrayList<MediaSession.QueueItem>();
        for (Station s : l) q.add(new MediaSession.QueueItem(describe(area, s, null), all.indexOf(s)));
        session.setQueueTitle(area.isEmpty() ? "채널" : area + " 채널");
        session.setQueue(q);
    }

    private boolean isFav(String id) { return Arrays.asList(favs().split(",")).contains(id); }

    private void toggleFav() {
        List<String> l = new ArrayList<String>();
        for (Station s : Catalog.favs(all, favs())) l.add(s.id);
        if (!l.remove(current)) l.add(current);
        StringBuilder b = new StringBuilder();
        for (String f : l) b.append(b.length() > 0 ? "," : "").append(f);
        Station.prefs(this).edit().putString("favs", b.toString()).apply();
        listsChanged();
        Runnable r = listener;
        if (r != null) r.run();   // 폰 화면이 열려 있으면 그쪽 별도 바뀐다
    }

    /** 듣는 동안 1분마다 프로그램이 바뀌었는지 본다. */
    private final Runnable air = new Runnable() { public void run() {
        h.removeCallbacks(this);
        if (!want) return;
        h.postDelayed(this, 60000);
        final Station s = station();
        if (OnAir.known(s)) { aired(); return; }
        POOL.execute(new Runnable() { public void run() {
            OnAir.load(PlayerService.this, s);
            h.post(new Runnable() { public void run() { if (want && s.id.equals(current)) aired(); } });
        }});
    }};
    private String airing = "";
    private long slot;

    private void aired() {
        if (!OnAir.title(station()).equals(airing)) publish(status);
        long now = System.currentTimeMillis() / 1800000;   // 프로그램이 바뀌는 정각과 30분에 목록도 새로 그린다
        if (slot != 0 && slot != now) for (String k : new String[]{HERE, AREA + area}) notifyChildrenChanged(k);
        slot = now;
    }

    private boolean known(String id) {
        for (Station s : all) if (s.id.equals(id)) return true;
        return false;
    }

    private void playItem(String media) {
        int cut = media == null ? -1 : media.lastIndexOf('/');
        if (cut < ITEM.length() || !media.startsWith(ITEM) || !known(media.substring(cut + 1))) return;
        area = media.substring(ITEM.length(), cut);
        play(media.substring(cut + 1));
    }

    private void search(String q) {
        if (q == null || q.trim().isEmpty()) { play(current); return; }
        List<Station> mine = order();
        Station s = Catalog.search(mine, all, q);
        if (s != null) { area = mine.contains(s) ? "" : s.region; play(s.id); }
        else if (!want) session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_ERROR, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .setErrorMessage("찾는 채널이 없어요").setActions(ACTIONS).build());
    }

    /** 즐겨찾기, 지역, 테마 색을 바꾸면 차 화면도 새로 그린다. */
    static void listsChanged() {
        final PlayerService p = self;
        if (p != null) p.h.post(new Runnable() { public void run() {
            if (self != p) return;
            p.publish(status);
            for (String k : new String[]{ROOT, HERE, REGIONS}) p.notifyChildrenChanged(k);
        }});
    }

    /** 차 화면에서 틀면 서비스가 연결만 된 상태다. 연결이 끊겨도 이어지도록 정식으로 시작해 둔다. 바로 뒤에 startForeground를 불러야 한다. */
    private void keepStarted() {
        if (started) return;
        Intent i = new Intent(this, PlayerService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) Context.class.getMethod("startForegroundService", Intent.class).invoke(this, i);
            else startService(i);
            started = true;
        } catch (Exception e) { Log.w(TAG, "start", e); }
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
        if (yielded) play(current);
        else if (want) { attempts = 0; connect(); }   // 이미 재생 중이면 다른 앱(내비·유튜브)의 소리 권한을 뺏지 않는다
        else if (on) play(current);
        else set("stopped");
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        started = true;
        String a = i == null ? null : i.getAction();
        if (PLAY.equals(a)) { String id = i.getStringExtra("id"); if (id != null) area = ""; play(id != null && known(id) ? id : current); }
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
        List<Station> l = area.isEmpty() ? order() : Catalog.local(all, area);
        play(Station.step(l, current, d).id);
    }

    @SuppressWarnings("deprecation")
    private void play(String id) {
        if (!id.equals(current)) notice = "";
        current = id;
        if (station().video.isEmpty()) video = false;
        Station.prefs(this).edit().putString("last", id).apply();
        want = true; slept = false; attempts = 0; handoff = false;
        endYield();
        if (!focused) {   // 이미 갖고 있으면 다시 요청하지 않는다. 안내 음성 중에 채널을 바꿔도 낮춘 음량이 유지된다
            ducked = false; h.removeCallbacks(duckTick);
            focused = requestFocus();
            if (!focused) { stopPlayback(); return; }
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
        endYield();
        release();
        abandonFocus();
        set("stopped");
    }

    /**
     * 다른 앱이 소리를 완전히 가져갔을 때. 일부 내비는 짧은 안내에도 이렇게 요청하고, 그러면 시스템이 돌려주지 않는다.
     * 잠시 멈추고 지켜보다가 짧은 소리가 끝나면 다시 틀고, 음악·영상처럼 길게 이어지면 완전히 멈춘다.
     */
    private boolean yielded, heard;
    private int quiet, waited;
    static final int LOOK = 500, QUIET = 1500, SHORT = 20000;

    private void yieldSound() {
        gen++;
        release();
        abandonFocus();
        yielded = true; heard = false; quiet = waited = 0;
        set("paused");
        h.postDelayed(watch, 1000);   // 방금 멈춘 라디오의 끝소리를 다른 앱 소리로 잘못 보지 않게 조금 기다린다
    }

    private void endYield() { yielded = false; h.removeCallbacks(watch); }

    private final Runnable watch = new Runnable() { public void run() {
        if (!yielded) return;
        waited += LOOK;
        if (am.isMusicActive() || am.getMode() != AudioManager.MODE_NORMAL) { heard = true; quiet = 0; } else quiet += LOOK;
        if (heard && quiet >= QUIET) play(current);
        else if (waited >= SHORT) stopPlayback();
        else h.postDelayed(this, LOOK);
    }};

    @Override public void onAudioFocusChange(int f) {
        if (!want) return;
        if (f == AudioManager.AUDIOFOCUS_LOSS) { focused = false; if (handoff) stopPlayback(); else yieldSound(); }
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
        ducked = false; focused = false; h.removeCallbacks(duckTick);
        if (focusRequest != null) try {
            AudioManager.class.getMethod("abandonAudioFocusRequest", Class.forName("android.media.AudioFocusRequest")).invoke(am, focusRequest);
            return;
        } catch (Exception e) { Log.w(TAG, "focus", e); }
        am.abandonAudioFocus(this);
    }

    /** 안내 문구는 소리가 나오기 시작하면 잠시 보여 주고 지운다. */
    private final Runnable clearNotice = new Runnable() { public void run() {
        notice = "";
        Runnable l = listener;
        if (l != null) l.run();
    }};

    /** 화면이 꺼진 동안에도 재연결과 취침 예약이 제때 돌게 한다. 20분쯤 계속 끊겨 있으면 배터리를 위해 놓는다. */
    private void hold(boolean on) {
        if (on == wake.isHeld()) return;
        if (on) { wake.acquire(); wifi.acquire(); } else { wake.release(); wifi.release(); }
    }

    private void set(String s) {
        status = s;
        hold(want && attempts <= 40);
        h.removeCallbacks(clearNotice);
        if (s.equals("playing") && !notice.isEmpty()) h.postDelayed(clearNotice, 12000);
        String title = publish(s);
        if (want) { keepStarted(); startForeground(1, notification(title)); }
        else stopForeground(true);
        if (want) { h.removeCallbacks(air); h.post(air); }
        Runnable l = listener;
        if (l != null) l.run();
    }

    static final String FAV = "fav";
    static final long ACTIONS = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
            | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
            | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID | PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM | PlaybackState.ACTION_PLAY_FROM_SEARCH;

    private android.graphics.Bitmap art;
    private String artKey = "";

    /** 잠금 화면, 블루투스, 안드로이드 오토에 지금 상태를 알린다. */
    private String publish(String s) {
        Station st = station();
        String title = st.org + " " + st.name;
        int ps = s.equals("playing") ? PlaybackState.STATE_PLAYING : s.equals("stopped") ? PlaybackState.STATE_STOPPED
                : s.equals("paused") ? PlaybackState.STATE_PAUSED : PlaybackState.STATE_BUFFERING;
        String media = ITEM + area + "/" + st.id, mhz = st.freq + " MHz";
        boolean fav = isFav(st.id);
        Bundle x = new Bundle();
        x.putString("androidx.media.PlaybackStateCompat.Extras.KEY_MEDIA_ID", media);
        session.setPlaybackState(new PlaybackState.Builder().setState(ps, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .setActions(ACTIONS).setActiveQueueItemId(all.indexOf(st)).setExtras(x)
                .addCustomAction(new PlaybackState.CustomAction.Builder(FAV, fav ? "즐겨찾기 해제" : "즐겨찾기 추가", fav ? R.drawable.star_on : R.drawable.star_off).build()).build());
        airing = OnAir.title(st);
        String colors = colors(), key = st.id + colors;
        if (!key.equals(artKey)) { art = Art.station(st, colors); artKey = key; }
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.equals("offline") ? "연결 안 됨 · 재시도 중" : airing.isEmpty() ? mhz : airing)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, airing.isEmpty() ? "" : mhz)
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, media)
                .putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, ArtProvider.uri(colors, "s", st.id).toString())
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, -1).build());
        queue();
        return title;
    }

    private PendingIntent action(String a, int code) {
        return PendingIntent.getService(this, code, new Intent(this, PlayerService.class).setAction(a),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @SuppressWarnings("deprecation")
    private Notification notification(String title) {
        Notification.Builder b = new Notification.Builder(this).setSmallIcon(R.drawable.note).setLargeIcon(art).setContentTitle(title)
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
        want = false; gen++; endYield(); h.removeCallbacks(clearNotice); h.removeCallbacks(air); release(); hold(false);
        abandonFocus();
        session.release();
        status = "stopped";
        super.onDestroy();
    }
}
