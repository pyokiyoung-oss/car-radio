package com.carradio;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
    private WebView web;
    private FrameLayout box;      // 영상 자리. 화면(HTML)이 알려 준 위치에 놓인다
    private TextureView tex;
    private Surface surface;
    private boolean full;
    private float bl, bt, bw, bh;

    private final Runnable push = new Runnable() { public void run() {
        web.post(new Runnable() { public void run() {
            web.evaluateJavascript("window.onState&&onState()", null);
            layoutVideo();
            keepScreen();
        }});
    }};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        bars();   // 지난번 테마 색으로 시작해 깜빡이지 않게 한다
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "Native");
        tex = new TextureView(this);
        tex.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) { surface = new Surface(t); PlayerService.attach(surface); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
                PlayerService.attach(null);
                if (surface != null) { surface.release(); surface = null; }
                return true;
            }
        });
        box = new FrameLayout(this);
        box.setBackgroundColor(Color.BLACK);
        box.setVisibility(View.GONE);
        box.addView(tex, new FrameLayout.LayoutParams(1, 1, Gravity.CENTER));
        box.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFull(!full); } });
        FrameLayout root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(box, new FrameLayout.LayoutParams(1, 1));
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) v.post(new Runnable() { public void run() { layoutVideo(); } });
            }
        });
        setContentView(root);
        IntentFilter power = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        power.addAction(Intent.ACTION_POWER_DISCONNECTED);
        registerReceiver(plug, power);
        web.loadUrl("file:///android_asset/index.html");
        PlayerService.listener = push;
        if (PlayerService.current.isEmpty()) PlayerService.current = Station.prefs(this).getString("last", "");
        if (b == null && "stopped".equals(PlayerService.status) && !PlayerService.current.isEmpty()
                && "1".equals(Station.prefs(this).getString("autoplay", "1"))) send(PlayerService.PLAY, null);
    }

    @Override protected void onResume() { super.onResume(); PlayerService.handoff = false; keepScreen(); }

    /** 충전기를 꽂거나 빼면 화면 켜 두기를 바로 바꾼다. */
    private final BroadcastReceiver plug = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { web.postDelayed(new Runnable() { public void run() { if (!isDestroyed()) keepScreen(); } }, 1000); }
    };

    @Override protected void onStop() { super.onStop(); PlayerService.leaveVideo(); }

    @Override protected void onDestroy() {
        unregisterReceiver(plug);
        if (PlayerService.listener == push) PlayerService.listener = null;
        web.destroy();
        super.onDestroy();
    }

    /** 영상을 볼 때와 전원이 연결된 기기(차)에서만 화면을 켜 둔다. 폰으로 소리만 들을 때는 꺼지게 둔다. */
    private void keepScreen() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean power = i == null || i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 1) != 0 || !i.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
        if (PlayerService.sleepAt > 0 || PlayerService.slept) power = false;   // 자는 동안 충전 중이어도 화면이 꺼지게
        if (power || PlayerService.video) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** 상태 표시줄과 바탕을 테마 색에 맞춘다. 밝은 테마에서는 위쪽 아이콘을 어둡게 한다. */
    private void bars() {
        int c = Color.parseColor(Station.prefs(this).getString("bar", "#0e1518"));
        lightBars = "1".equals(Station.prefs(this).getString("barLight", "0"));
        getWindow().setStatusBarColor(c);
        getWindow().setNavigationBarColor(android.os.Build.VERSION.SDK_INT < 26 && lightBars ? Color.BLACK : c);
        web.setBackgroundColor(c);
        systemUi();
    }

    private boolean lightBars;

    private void systemUi() {
        getWindow().getDecorView().setSystemUiVisibility(full ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                : lightBars ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10 /* 밝은 내비게이션 바, API 26 */ : 0);
    }

    private void setFull(boolean on) {
        full = on;
        systemUi();
        layoutVideo();
    }

    private void layoutVideo() {
        boolean on = PlayerService.video && bw > 0;
        if (!on) {
            box.setVisibility(View.GONE);
            if (full) setFull(false);
            return;
        }
        float d = getResources().getDisplayMetrics().density;
        int w = full ? web.getWidth() : Math.round(bw * d), h = full ? web.getHeight() : Math.round(bh * d);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams();
        p.width = w; p.height = h;
        p.leftMargin = full ? 0 : Math.round(bl * d); p.topMargin = full ? 0 : Math.round(bt * d);
        box.setLayoutParams(p);
        int vw = PlayerService.videoW, vh = PlayerService.videoH;   // 비율을 지키고 남는 곳은 검게
        float s = Math.min(w / (float) vw, h / (float) vh);
        FrameLayout.LayoutParams t = (FrameLayout.LayoutParams) tex.getLayoutParams();
        t.width = Math.max(1, Math.round(vw * s)); t.height = Math.max(1, Math.round(vh * s));
        tex.setLayoutParams(t);
        box.setVisibility(View.VISIBLE);
    }

    @Override public void onBackPressed() {
        if (full) { setFull(false); return; }
        web.evaluateJavascript("closePanel()", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if (!"true".equals(v)) moveTaskToBack(true); }
        });
    }

    private void send(String action, String id) {
        startService(new Intent(this, PlayerService.class).setAction(action).putExtra("id", id));
    }

    private void openYoutube(String url) {
        if (!url.startsWith("https://www.youtube.com/")) return;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        PlayerService.handoff = true;
        try { startActivity(new Intent(i).setPackage("com.google.android.youtube")); }
        catch (ActivityNotFoundException e) {
            try { startActivity(i); } catch (ActivityNotFoundException x) { android.widget.Toast.makeText(this, "유튜브 앱을 먼저 설치해 주세요", 1).show(); }
        }
    }

    private static final java.util.concurrent.ExecutorService POOL = java.util.concurrent.Executors.newFixedThreadPool(3);

    /** 편성표를 뒤에서 받아 화면에 넘긴다. 하루치는 파일로 두어 앱을 다시 열어도 데이터를 쓰지 않는다. 실패해도 재생과는 무관하다. */
    private void loadGuide(final String id) {
        POOL.execute(new Runnable() { public void run() {
            String json = "null";
            long now = System.currentTimeMillis();
            final String day = Guide.ymd(Guide.kst(now), "");
            try {
                Station s = null;
                for (Station x : Station.parse(Station.json(MainActivity.this))) if (x.id.equals(id)) s = x;
                if (s != null && !s.guide.isEmpty()) {
                    boolean keep = !Guide.nowOnly(s.guide), dawn = Guide.minute(Guide.kst(now)) < 300;   // 새벽 5시에 편성표가 바뀐다
                    java.io.File dir = new java.io.File(getCacheDir(), "guide"), f = new java.io.File(dir, s.guide.replace(':', '_') + "_" + day + (dawn ? "a" : "b"));
                    if (keep && f.exists()) json = Station.read(new java.io.FileInputStream(f));
                    else {
                        java.util.List<Guide.Prog> l = Guide.load(s.guide, now, Guide.WEB);
                        if (!l.isEmpty()) {
                            json = Guide.toJson(l);
                            if (keep) {
                                dir.mkdirs();
                                java.io.File[] old = dir.listFiles();
                                if (old != null) for (java.io.File o : old) if (!o.getName().contains("_" + day)) o.delete();
                                java.io.File tmp = java.io.File.createTempFile("g", ".tmp", getCacheDir());
                                java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
                                try { o.write(json.getBytes("UTF-8")); } finally { o.close(); }
                                tmp.renameTo(f);
                            }
                        }
                    }
                }
            } catch (Exception e) { android.util.Log.w(PlayerService.TAG, "guide " + id, e); }
            final String js = "window.onGuide&&onGuide(" + org.json.JSONObject.quote(id) + ",'" + day + "'," + json + ")";
            runOnUiThread(new Runnable() { public void run() { if (!isDestroyed()) web.evaluateJavascript(js, null); } });
        }});
    }

    private void openPage(String id) {
        try {
            for (Station s : Station.parse(Station.json(this))) if (s.id.equals(id) && !s.page.isEmpty()) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s.page)));
        } catch (ActivityNotFoundException e) { android.widget.Toast.makeText(this, "인터넷 브라우저가 없어 열 수 없어요", 1).show(); }
        catch (org.json.JSONException e) { throw new RuntimeException(e); }
    }

    private final class Bridge {
        @JavascriptInterface public void guide(String id) { loadGuide(id); }
        @JavascriptInterface public void page(final String id) { runOnUiThread(new Runnable() { public void run() { openPage(id); } }); }
        @JavascriptInterface public String stations() { return Station.json(MainActivity.this); }
        @JavascriptInterface public String status() { return PlayerService.status; }
        @JavascriptInterface public String notice() { return PlayerService.notice; }
        @JavascriptInterface public boolean video() { return PlayerService.video; }
        @JavascriptInterface public String current() { return PlayerService.current; }
        @JavascriptInterface public String get(String k, String d) { return Station.prefs(MainActivity.this).getString(k, d); }
        @JavascriptInterface public void set(String k, String v) { Station.prefs(MainActivity.this).edit().putString(k, v).apply(); }
        @JavascriptInterface public void play(String id) { send(PlayerService.PLAY, id); }
        /** 다른 앱과 화면을 나눠 쓰는 중인가 (API 24의 isInMultiWindowMode, 리플렉션) */
        @JavascriptInterface public boolean multi() {
            try { return (Boolean) Activity.class.getMethod("isInMultiWindowMode").invoke(MainActivity.this); } catch (Exception e) { return false; }
        }
        @JavascriptInterface public int sleepTotal() { return PlayerService.sleepTotal; }
        @JavascriptInterface public int sleepLeft() { return PlayerService.sleepLeft(); }
        @JavascriptInterface public void sleep(int min) {
            startService(new Intent(MainActivity.this, PlayerService.class).setAction(PlayerService.SLEEP).putExtra("min", min));
        }
        @JavascriptInterface public void bars(String color, boolean light) {
            if (!color.matches("#[0-9a-f]{6}")) return;
            Station.prefs(MainActivity.this).edit().putString("bar", color).putString("barLight", light ? "1" : "0").apply();
            runOnUiThread(new Runnable() { public void run() { MainActivity.this.bars(); } });
        }
        @JavascriptInterface public void cmd(String c) { send(c, null); }
        @JavascriptInterface public void youtube(final String url) { runOnUiThread(new Runnable() { public void run() { openYoutube(url); } }); }
        @JavascriptInterface public void box(final float l, final float t, final float w, final float h) {
            runOnUiThread(new Runnable() { public void run() { bl = l; bt = t; bw = w; bh = h; layoutVideo(); } });
        }
    }
}
