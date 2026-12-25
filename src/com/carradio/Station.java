package com.carradio;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** 방송국 목록과, 재생 직전에 실제 스트림 주소를 받아오는 부분. */
final class Station {
    static final String UA = "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    final String id, org, name, kind, src, video, guide, page;

    /** 지금은 영상이 없는 시간. */
    static final class OffAir extends IOException { OffAir() { super("off air"); } }

    Station(JSONObject o) throws JSONException {
        id = o.getString("id"); org = o.getString("org"); name = o.getString("name");
        kind = o.getString("kind"); src = o.getString("src"); video = o.optString("v"); guide = o.optString("s"); page = o.optString("g");
    }

    static String json(Context c) {
        try {
            return read(c.getAssets().open("stations.json"));
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    static List<Station> parse(String json) throws JSONException {
        List<Station> out = new ArrayList<Station>();
        JSONArray a = new JSONArray(json);
        for (int i = 0; i < a.length(); i++) out.add(new Station(a.getJSONObject(i)));
        return out;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("radio", 0); }

    /** 화면이 저장해 둔 표시 순서. 이전/다음은 이 순서대로 돈다. */
    static List<Station> ordered(List<Station> all, String ids) {
        List<Station> out = new ArrayList<Station>();
        for (String f : ids.split(",")) for (Station s : all) if (s.id.equals(f)) out.add(s);
        return out.isEmpty() ? all : out;
    }

    static Station step(List<Station> list, String id, int d) {
        for (int i = 0; i < list.size(); i++)
            if (list.get(i).id.equals(id)) return list.get((i + d + list.size()) % list.size());
        return list.get(0);
    }

    /** 보이는 라디오 주소. 꺼져 있는 시간에는 방송사가 주소만 주고 열리지 않으므로 한 번 확인한다. */
    String resolveVideo() throws Exception {
        int i = video.indexOf(':');
        String k = video.substring(0, i), v = video.substring(i + 1), url;
        if (k.equals("kbs")) url = parseKbs(get(KBS + v, "https://radio.kbs.co.kr/"), false);
        else if (k.equals("sbs")) url = checkUrl(get(SBS + v + "?protocol=hls&ssl=Y", "https://www.sbs.co.kr/"));
        else url = v;
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", UA);
            int code = c.getResponseCode();
            if (code == 404 || code == 410) throw new OffAir();
            if (code >= 400) throw new IOException("HTTP " + code);   // 서버 문제는 '영상이 없는 시간'과 구분한다
        } finally { c.disconnect(); }
        return url;
    }

    static final String KBS = "https://cfpwwwapi.kbs.co.kr/api/v1/landing/live/channel_code/";
    static final String SBS = "https://apis.sbs.co.kr/play-api/1.0/livestream/";

    /** 이 서버는 옛 암호 방식만 받아서 새 기기의 HTTPS가 끊길 수 있다. 그때만 HTTP로 다시 부르고, 답은 MBC의 https 주소만 받는다. */
    private String mbc() throws IOException {
        String u = "sminiplay.imbc.com/aacplay.ashx?agent=webapp&channel=" + src, r;
        try { r = get("https://" + u, "https://mini.imbc.com/"); }
        catch (javax.net.ssl.SSLException e) { r = get("http://" + u, "https://mini.imbc.com/"); }
        r = checkUrl(r);
        String host = new URL(r).getHost();
        if (!r.startsWith("https://") || !host.endsWith(".imbc.com")) throw new IOException("unexpected MBC address");
        return r;
    }

    String resolve() throws Exception {
        if (kind.equals("kbs")) return parseKbs(get(KBS + src, "https://radio.kbs.co.kr/"), true);
        if (kind.equals("mbc")) return mbc();
        if (kind.equals("sbs")) return checkUrl(get(SBS + src + "?protocol=hls&ssl=Y", "https://www.sbs.co.kr/"));
        if (kind.equals("bsmbc")) return "https://brook.bsmbc.com/live/BusanMBC_" + src + "_onairstream." + busanCode(System.currentTimeMillis()) + "/playlist.m3u8";
        return src;
    }

    /** 부산MBC 주소에는 한국 날짜(yyMMdd)를 글자로 바꾼 값이 들어간다. */
    static String busanCode(long now) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyMMdd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Seoul"));
        StringBuilder b = new StringBuilder();
        for (char c : f.format(new Date(now)).toCharArray()) b.append("qhsagbjcpd".charAt(c - '0'));
        return b.toString();
    }

    static String parseKbs(String body, boolean radio) throws Exception {
        JSONArray a = new JSONObject(body).getJSONArray("channel_item");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (radio == "radio".equals(o.optString("media_type"))) return checkUrl(o.optString("service_url"));
        }
        if (!radio) throw new OffAir();
        throw new IOException("KBS: no radio item");
    }

    static String checkUrl(String s) throws IOException {
        s = s.trim().split("\\s+")[0];
        if (!s.startsWith("http://") && !s.startsWith("https://")) throw new IOException("bad stream address");
        return s;
    }

    static String get(String url, String referer) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Referer", referer);
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            return read(c.getInputStream());
        } finally { c.disconnect(); }
    }

    static String read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { in.close(); }
    }
}
