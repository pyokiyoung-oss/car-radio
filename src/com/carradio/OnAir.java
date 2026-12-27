package com.carradio;

import android.content.Context;
import android.util.Log;
import java.util.*;
import org.json.*;

/** 채널마다 지금 방송 중인 프로그램 이름. 편성표 파일을 앱 화면과 함께 쓴다. */
final class OnAir {
    private static final class Day { String ymd; JSONArray list; long at; }
    private static final Map<String, Day> DAYS = new HashMap<String, Day>();

    /** 알고 있으면 프로그램 이름, 모르면 빈 글자. */
    static synchronized String title(Station s) {
        Day d = DAYS.get(s.id);
        if (d == null || d.list == null) return "";
        Calendar c = Guide.kst(System.currentTimeMillis());
        int m = Guide.minute(c);
        if (!d.ymd.equals(Guide.ymd(c, ""))) m += Guide.DAY;   // 자정이 지났다
        for (int i = 0; i < d.list.length(); i++) {
            JSONArray p = d.list.optJSONArray(i);
            if (p != null && p.optInt(0) <= m && m < p.optInt(1)) return p.optString(2);
        }
        return "";
    }

    /** 더 물어볼 것이 없는가. 실패했거나 빈 시간이면 5분 뒤에 다시 묻는다. */
    static synchronized boolean known(Station s) {
        Day d = DAYS.get(s.id);
        return s.guide.isEmpty() || !title(s).isEmpty() || d != null && System.currentTimeMillis() - d.at < 300000;
    }

    /** 인터넷을 쓰므로 뒤에서 부른다. */
    static void load(Context c, Station s) {
        Day d = new Day();
        d.at = System.currentTimeMillis();
        d.ymd = Guide.ymd(Guide.kst(d.at), "");
        try { d.list = new JSONArray(Guide.today(c, s, d.at)); }
        catch (Exception e) { Log.w(PlayerService.TAG, "onair " + s.id, e); }
        synchronized (OnAir.class) { DAYS.put(s.id, d); }
    }
}
