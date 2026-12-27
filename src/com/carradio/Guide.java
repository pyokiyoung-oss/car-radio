package com.carradio;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * 편성표. 방송사마다 다른 자료를 [시작분, 끝분, 제목, 진행자] 목록으로 맞춘다.
 * 시각은 한국 시간 '오늘 0시'부터의 분이다(전날 심야는 음수, 다음 날 새벽은 1440 이상).
 * 자료 형식은 공개 프로젝트 blomdhal22/k-iradio(MIT)와 Kang-Jacob-GitLB/episodive의 조사 내용을 참고했다.
 */
final class Guide {
    static final int DAY = 1440;
    static final class Prog {
        int s, e; String t, h;
        Prog(int s, int e, String t, String h) { this.s = s; this.e = e; this.t = t; this.h = h; }
    }
    interface Net { String fetch(String url, String post) throws IOException; }

    private static final Map<String, String> RAW = new HashMap<String, String>();   // 여러 채널이 함께 쓰는 큰 응답

    /** 지금 프로그램만 주는 자료인가 (자주 다시 읽어야 함) */
    static boolean nowOnly(String spec) { return spec.startsWith("tbn:") || spec.startsWith("tbs:"); }

    static Calendar kst(long now) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul"), Locale.US);
        c.setTimeInMillis(now);
        return c;
    }
    static int minute(Calendar c) { return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    static String ymd(Calendar c, String sep) {
        return String.format(Locale.US, "%04d%s%02d%s%02d", c.get(Calendar.YEAR), sep, c.get(Calendar.MONTH) + 1, sep, c.get(Calendar.DATE));
    }

    static List<Prog> load(String spec, long now, Net net) throws Exception {
        String[] a = spec.split(":", -1);
        String k = a[0];
        Calendar today = kst(now), yest = kst(now - 86400000L);
        List<Prog> out = new ArrayList<Prog>();
        if (k.equals("kbs")) {
            JSONArray days = new JSONArray(net.fetch("https://static.api.kbs.co.kr/mediafactory/v1/schedule/weekly?rtype=json&local_station_code=" + a[1]
                    + "&channel_code=" + a[2] + "&program_planned_date_from=" + ymd(yest, "") + "&program_planned_date_to=" + ymd(today, ""), null));
            for (int i = 0; i < days.length(); i++) {
                JSONObject d = days.getJSONObject(i);
                JSONArray l = d.optJSONArray("schedules");
                for (int j = 0; l != null && j < l.length(); j++) {
                    JSONObject o = l.getJSONObject(j);
                    String date = o.optString("program_planned_date", d.optString("program_planned_date"));
                    int off = date.equals(ymd(today, "")) ? 0 : date.equals(ymd(yest, "")) ? -DAY : 9999;
                    if (off != 9999) add(out, off, o.optString("program_planned_start_time"), o.optString("program_planned_end_time"), o.optString("program_title"), o.optString("program_staff"));
                }
            }
        } else if (k.equals("mbc")) {
            JSONArray l = new JSONArray(shared("https://miniapi.imbc.com/Schedule/schedulelist", null, ymd(today, ""), net));
            for (int d = -1; d <= 0; d++) {
                String day = "일월화수목금토".substring((d == 0 ? today : yest).get(Calendar.DAY_OF_WEEK) - 1).substring(0, 1);
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    if (a[1].equals(o.optString("Channel")) && o.optString("LiveDays").contains(day))
                        add(out, d * DAY, o.optString("StartTime"), o.optString("EndTime"), o.optString("ProgramTitle"), null);
                }
            }
        } else if (k.equals("sbs")) {
            for (int d = -1; d <= 0; d++) try {
                Calendar c = d == 0 ? today : yest;
                JSONArray l = new JSONArray(net.fetch("https://static.cloud.sbs.co.kr/schedule/" + c.get(Calendar.YEAR) + "/" + (c.get(Calendar.MONTH) + 1) + "/" + c.get(Calendar.DATE) + "/" + a[1] + ".json", null));
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    add(out, d * DAY, o.optString("start_time"), o.optString("end_time"), o.optString("title"), null);
                }
            } catch (IOException e) { if (d == 0) throw e; }
        } else if (k.equals("cbs")) {
            JSONArray l = new JSONObject(shared("https://www.cbs.co.kr/schedule/radio/ajax", "", ymd(today, ""), net)).getJSONArray(a[1]);
            for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.getJSONObject(i), p = o.optJSONObject("program");
                String date = o.optString("date");
                if (date.length() > 0 && !date.equals(ymd(today, "-"))) continue;
                String mc = text(o, "mc");
                if (mc.isEmpty() && p != null) mc = text(p, "mc");
                add(out, 0, o.optString("startTime"), o.optString("endTime"), o.optString("name"), mc);
            }
        } else if (k.equals("tbn")) {
            String t = net.fetch("https://www.tbn.or.kr/onair/tbnlive.tbn?area_code=" + a[1], null);
            Matcher n = Pattern.compile("<b id=\"forumName\">([^<]*)</b>").matcher(t), m = Pattern.compile("<span id=\"mcInfo\"[^>]*>([^<]*)</span>").matcher(t);
            if (n.find() && m.find()) {
                Matcher w = Pattern.compile("(\\d{1,2}:\\d{2})\\s*~\\s*(\\d{1,2}:\\d{2})").matcher(m.group(1)), mc = Pattern.compile("MC :([^│]*)").matcher(m.group(1));
                if (w.find()) {
                    add(out, 0, w.group(1), w.group(2), n.group(1), mc.find() ? mc.group(1) : null);
                    if (out.size() == 1 && out.get(0).s > minute(today) + 720) { out.get(0).s -= DAY; out.get(0).e -= DAY; }
                }
            }
        } else {
            // 하루치를 날짜로 부르는 곳. 하루가 5시에 시작하는 편성표는 새벽에 전날 것을 본다.
            boolean five = !(k.equals("ytn") || k.equals("tbs") || k.equals("ubc") || k.equals("cbsapp"));
            int start = five ? 300 : 0;
            boolean prev = minute(today) < start;
            Calendar c = prev ? yest : today;
            int off = prev ? -DAY : 0;
            String d = ymd(c, ""), dd = ymd(c, "-");
            if (k.equals("ebs")) {
                JSONArray l = new JSONObject(net.fetch("https://5dang.ebs.co.kr/onair/scheduleNew.json?channelCodeString=RADIO&mode=newlist", null)).getJSONArray("program");
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    if (d.equals(o.optString("onairDate"))) day(out, off, start, o.optString("start"), o.optString("end"), o.optString("title"), null);
                }
            } else if (k.equals("cbsapp")) {
                JSONArray l = new JSONObject(net.fetch("https://appradio.cbs.co.kr/51/GetInfo_ProgSchedule.asp?station=" + a[1] + "&ch=" + a[2] + "&fetchDate=" + dd, null)).getJSONArray("ProgSchedule");
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    day(out, off, start, String.format(Locale.US, "%04d", o.getInt("start")), String.format(Locale.US, "%04d", o.getInt("end")), o.optString("pname"), null);
                }
            } else if (k.equals("knn")) {
                JSONArray l = new JSONObject(net.fetch("http://bis.knn.co.kr/out/BpSchDayListActionM.do?apiYn=Y&searchConChId=" + a[1] + "&searchConSchDt=" + d, null)).getJSONArray("resultData");
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    day(out, off, start, o.optString("schStartTime"), o.optString("schEndTime"), URLDecoder.decode(o.optString("schKnm"), "UTF-8"), null);
                }
            } else if (k.equals("ubc")) items(out, off, start, new JSONObject(net.fetch("https://www.ubc.co.kr/api/broadcast/schedule/?type=RADIO&date=" + d, null)).getJSONArray("items"), "start_time", "end_time", "title");
            else if (k.equals("jibs")) items(out, off, start, new JSONObject(net.fetch("https://media.jibs.co.kr/api/v1/live/schedule?work_date=" + dd + "&lch_id=2", null)).getJSONArray("schedule"), "start_time", "end_time", "title");
            else if (k.equals("cjb")) items(out, off, start, new JSONArray(net.fetch("https://www.cjb.co.kr/base/php/onair_ajax.php?mod=radio&moveDate=" + dd, null)), "sch_start_time", "sch_end_time", "sch_knm");
            else if (k.equals("ytn")) html(out, off, start, net.fetch("https://radio.ytn.co.kr/schedule/daily.php?ymd=" + d, null),
                    "<div class=\"time\">\\s*(\\d{2}:\\d{2})\\s*-\\s*</div>\\s*<div class=\"name\">([\\s\\S]*?)</div>");
            else if (k.equals("tjb")) html(out, off, start, net.fetch("https://www.tjb.co.kr/sub0502", null),
                    "<td class=\"time\">\\s*(\\d{2}:\\d{2})\\s*</td>[\\s\\S]*?<td class=\"program\">([^<]*)</td>");
            else if (k.equals("tbc")) html(out, off, start, net.fetch("https://www.tbc.co.kr/schedule/?mid=7_181&sYear=" + c.get(Calendar.YEAR) + "&sMonth=" + (c.get(Calendar.MONTH) + 1) + "&sDate=" + c.get(Calendar.DATE), null),
                    "<td scope=\"col\" class=\"[^\"]*\">(\\d{2}:\\d{2})</td><td scope=\"col\"[^>]*>([^<]*)");
            else if (k.equals("kbc")) {
                String t = net.fetch("https://www.ikbc.co.kr/schedule/fm?date=" + d, null);
                Matcher m = Pattern.compile("<div class=\"date\">([\\d.]+)</div>").matcher(t);
                int i = 0, at = -1;
                while (m.find()) { if (m.group(1).endsWith(dd.substring(5).replace('-', '.'))) at = i; i++; }
                String[] days = t.split("<div class=\"slide time_table\">");
                if (at >= 0 && at + 1 < days.length) html(out, off, start, days[at + 1], "<div class=\"airtime\">\\s*([^<\\s]*)\\s*</div>[\\s\\S]*?<div class=\"text_box box1\">\\s*<div class=\"title\">([^<]*)</div>");
            } else if (k.equals("tbs")) {
                Matcher b = Pattern.compile("<div class=\"nextPro\">([\\s\\S]*?)</div>").matcher(net.fetch("http://tbs.seoul.kr/fm/index.do", null));
                while (b.find()) {
                    Matcher w = Pattern.compile("(\\d{2}:\\d{2})\\s*~\\s*(\\d{2}:\\d{2})").matcher(b.group(1)), n = Pattern.compile("<p class=\"title\">([^<]*)</p>").matcher(b.group(1)),
                            mc = Pattern.compile("<p class=\"mc\">[^<]*?-\\s*([^<]*)</p>").matcher(b.group(1));
                    if (w.find() && n.find()) day(out, off, start, w.group(1), w.group(2), n.group(1), mc.find() ? mc.group(1) : null);
                }
            }
        }
        return tidy(out);
    }

    /** MBC·CBS는 응답 하나에 여러 채널이 들어 있어 하루에 한 번만 받는다. */
    private static synchronized String shared(String url, String post, String day, Net net) throws IOException {
        String v = RAW.get(url + day);
        if (v == null) { v = net.fetch(url, post); RAW.clear(); RAW.put(url + day, v); }
        return v;
    }

    private static String text(JSONObject o, String k) { return o.isNull(k) ? "" : o.optString(k).trim(); }

    private static void items(List<Prog> out, int off, int start, JSONArray l, String s, String e, String t) throws JSONException {
        for (int i = 0; i < l.length(); i++) { JSONObject o = l.getJSONObject(i); day(out, off, start, o.optString(s), o.optString(e), o.optString(t), null); }
    }

    private static void html(List<Prog> out, int off, int start, String body, String regex) {
        Matcher m = Pattern.compile(regex).matcher(body);
        while (m.find()) day(out, off, start, m.group(1), null, m.group(2).replaceAll("<[^>]+>", ""), null);
    }

    /** 하루가 start분에 시작하는 편성표: 그보다 이른 시각은 다음 날 새벽이다. */
    private static void day(List<Prog> out, int off, int start, String s, String e, String t, String h) {
        int m = min(s);
        add(out, m >= 0 && m < start ? off + DAY : off, s, e, t, h);
    }

    /** '14:30' '1430' '14300000' → 분. 못 읽으면 -1 */
    static int min(String s) {
        if (s == null) return -1;
        s = s.trim();
        Matcher m = Pattern.compile("^(\\d{1,2}):(\\d{2})").matcher(s);
        if (!m.find()) { m = Pattern.compile("^(\\d{2})(\\d{2})").matcher(s); if (!m.find()) return -1; }
        return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
    }

    private static void add(List<Prog> out, int off, String s, String e, String t, String h) {
        int a = min(s), b = min(e);
        t = clean(t);
        if (a < 0 || t.isEmpty()) return;
        if (b == DAY - 1) b = DAY;                // 23:59 → 24:00
        if (b >= 0) while (b <= a) b += DAY;
        h = h == null ? "" : clean(h);
        if (h.equals("null") || (!h.isEmpty() && t.contains(h))) h = "";
        out.add(new Prog(off + a, b < 0 ? Integer.MIN_VALUE : off + b, t, h));
    }

    static String clean(String t) {
        if (t == null) return "";
        return t.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&nbsp;", " ").replace("&amp;", "&")
                .replaceAll("\\s+", " ").trim().replaceAll("\\s*\\(?\\d+([,~]\\d+)*부\\)?$", "").trim();
    }

    /** 시간순으로 세우고, 끝 시각을 채우고, 이어지는 같은 프로그램은 합치고, 5분 이하 토막은 앞에 붙인다. */
    static List<Prog> tidy(List<Prog> l) {
        Collections.sort(l, new Comparator<Prog>() { public int compare(Prog a, Prog b) { return a.s != b.s ? (a.s < b.s ? -1 : 1) : 0; } });
        List<Prog> u = new ArrayList<Prog>(), out = new ArrayList<Prog>();
        for (Prog p : l) if (u.isEmpty() || u.get(u.size() - 1).s != p.s) u.add(p);
        for (int i = 0; i < u.size(); i++) {
            Prog p = u.get(i);
            int next = i + 1 < u.size() ? u.get(i + 1).s : Integer.MAX_VALUE;
            if (p.e == Integer.MIN_VALUE) p.e = next == Integer.MAX_VALUE ? p.s + 120 : next;
            p.e = Math.min(p.e, next);
        }
        for (Prog p : u) {
            if (p.t.matches(".*정파\\d*$")) continue;
            Prog q = out.isEmpty() ? null : out.get(out.size() - 1);
            if (q != null && q.e == p.s && (p.t.equals(q.t) || p.e - p.s <= 5)) q.e = p.e;
            else out.add(p);
        }
        return out;
    }

    /** 오늘 편성표(JSON). 하루치는 파일로 두어 다시 열어도 데이터를 쓰지 않는다. 없으면 "null". */
    static String today(android.content.Context c, Station s, long now) throws Exception {
        if (s.guide.isEmpty()) return "null";
        String day = ymd(kst(now), "");
        boolean keep = !nowOnly(s.guide), dawn = minute(kst(now)) < 300;   // 새벽 5시에 편성표가 바뀐다
        File dir = new File(c.getCacheDir(), "guide"), f = new File(dir, s.guide.replace(':', '_') + "_" + day + (dawn ? "a" : "b"));
        if (keep && f.exists()) return Station.read(new FileInputStream(f));
        List<Prog> l = load(s.guide, now, WEB);
        if (l.isEmpty()) return "null";
        String json = toJson(l);
        if (keep) try {   // 저장에 실패해도 받은 편성표는 보여 준다
            dir.mkdirs();
            File[] old = dir.listFiles();
            if (old != null) for (File o : old) if (!o.getName().contains("_" + day)) o.delete();
            File tmp = File.createTempFile("guide", ".tmp", c.getCacheDir());   // 앞 글자는 3자 이상이어야 한다
            FileOutputStream o = new FileOutputStream(tmp);
            try { o.write(json.getBytes("UTF-8")); } finally { o.close(); }
            if (!tmp.renameTo(f)) tmp.delete();
        } catch (Exception e) { android.util.Log.w(PlayerService.TAG, "guide save", e); }
        return json;
    }

    static String toJson(List<Prog> l) throws JSONException {
        JSONArray a = new JSONArray();
        for (Prog p : l) a.put(new JSONArray().put(p.s).put(p.e).put(p.t).put(p.h));
        return a.toString();
    }

    static final Net WEB = new Net() { public String fetch(String url, String post) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000); c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", Station.UA);
            c.setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9");
            if (post != null) {
                c.setDoOutput(true); c.setRequestMethod("POST");
                c.setRequestProperty("X-Requested-With", "XMLHttpRequest");
                OutputStream o = c.getOutputStream(); o.write(post.getBytes("UTF-8")); o.close();
            }
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            return Station.read(c.getInputStream());
        } finally { c.disconnect(); }
    }};
}
