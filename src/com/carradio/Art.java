package com.carradio;

import android.graphics.*;
import java.util.*;

/** 차 화면과 잠금 화면에 보낼 그림. 앱의 테마 색으로 큰 주파수와 다이얼을 그린다. */
final class Art {
    static final int PX = 480;
    /** 바탕, 글씨, 흐린 글씨, 포인트, 바탕 위쪽, 눈금. 앱을 열면 고른 테마의 색으로 바뀐다. */
    static final String NIGHT = "0e1518,f4efe4,b4b2ab,ff6a3d,28312f,575a57";

    static String colors(String saved) { return saved != null && saved.matches("[0-9a-f]{6}(,[0-9a-f]{6}){5}") ? saved : NIGHT; }

    private final int[] c = new int[6];
    private final Bitmap out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
    private final Canvas g = new Canvas(out);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Art(String colors) {
        String[] a = colors(colors).split(",");
        for (int i = 0; i < 6; i++) c[i] = 0xff000000 | Integer.parseInt(a[i], 16);
        p.setShader(new LinearGradient(0, 0, 0, PX, c[4], c[0], Shader.TileMode.CLAMP));
        g.drawRect(0, 0, PX, PX, p);
        p.setShader(null);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    }

    /** 폭에 맞춰 줄여서 가운데에 쓴다. */
    private void text(String s, float size, float width, float y, int color) {
        p.setColor(color);
        p.setTextSize(size);
        float w = p.measureText(s);
        if (w > width) p.setTextSize(size * width / w);
        g.drawText(s, PX / 2f, y, p);
    }

    private void bar(float x, float w, float top, float bottom, int color) {
        p.setColor(color);
        g.drawRoundRect(new RectF(x - w / 2, top, x + w / 2, bottom), w / 2, w / 2, p);
    }

    static Bitmap station(Station s, String colors) {
        Art a = new Art(colors);
        a.text(s.region.equals(Catalog.HOME) ? s.org : s.org + " " + Catalog.city(s), 72, 400, 104, a.c[2]);
        a.text(s.freq, 200, 428, 292, a.c[1]);
        float left = 44, span = PX - 2 * left, f = Float.parseFloat(s.freq);
        for (int m = 88; m <= 108; m += 2) a.bar(left + span * (m - 88) / 20f, 6, m % 4 == 0 ? 352 : 372, 420, a.c[5]);
        a.bar(left + span * (Math.max(88, Math.min(108, f)) - 88) / 20f, 16, 336, 436, a.c[3]);
        return a.out;
    }

    static Bitmap region(String name, int count, String colors) {
        Art a = new Art(colors);
        String[] w = name.split("·");
        if (w.length == 1) a.text(name, 170, 400, 268, a.c[1]);
        else { a.text(w[0], 136, 400, 172, a.c[1]); a.text(w[1], 136, 400, 312, a.c[1]); }
        a.text(count + "개 채널", 60, 400, 410, a.c[3]);
        return a.out;
    }
}
