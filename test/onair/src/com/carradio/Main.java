package com.carradio;

import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** 앱의 편성표 코드로 모든 채널을 받아 본다: 처음 받기, 저장된 것 읽기, 저장이 안 되는 기기. */
public class Main {
    static final android.content.Context C = new android.content.Context();

    static Map<String, String> pass(List<Station> l) throws Exception {
        ExecutorService x = Executors.newFixedThreadPool(6);
        final Map<String, String> r = new ConcurrentHashMap<String, String>();
        for (final Station s : l) x.execute(new Runnable() { public void run() {
            String json = "null";
            try { json = Guide.today(C, s, System.currentTimeMillis()); } catch (Exception e) { json = "실패 " + e; }
            OnAir.load(C, s);
            r.put(s.id, OnAir.title(s) + "\t" + json);
        }});
        x.shutdown();
        x.awaitTermination(60, TimeUnit.SECONDS);
        return r;
    }

    public static void main(String[] z) throws Exception {
        List<Station> l = new ArrayList<Station>();
        for (Station s : Station.parse(Station.json(C))) if (!s.guide.isEmpty()) l.add(s);
        C.dir = new File(z[0]);
        Map<String, String> a = pass(l);
        int list = 0, title = 0;
        for (Station s : l) {
            String[] v = a.get(s.id).split("\t", 2);
            boolean ok = v[1].startsWith("[[");
            if (ok) list++;
            if (!v[0].isEmpty()) title++;
            if (!ok || v[0].isEmpty()) System.out.println("확인  " + s.region + " " + s.org + " " + s.name + " (" + s.guide + ") " + (ok ? "지금 시간이 비어 있음" : v[1]));
            else if (s.region.equals(Catalog.HOME)) System.out.println("  " + s.org + " " + s.name + ": " + v[0]);
        }
        System.out.println("편성표 " + list + "/" + l.size() + ", 지금 방송 이름 " + title + "/" + l.size());
        List<Station> kept = new ArrayList<Station>();
        for (Station s : l) if (!Guide.nowOnly(s.guide) && a.get(s.id).contains("\t[[")) kept.add(s);
        int files = new File(C.dir, "guide").list().length, tmp = 0;
        for (String n : C.dir.list()) if (n.endsWith(".tmp")) tmp++;
        Set<String> specs = new HashSet<String>();
        for (Station s : kept) specs.add(s.guide);
        long t = System.currentTimeMillis();
        Map<String, String> b = pass(kept);
        t = System.currentTimeMillis() - t;
        boolean same = files == specs.size() && tmp == 0;
        for (Station s : kept) same &= b.get(s.id).equals(a.get(s.id));
        System.out.println((same ? "통과" : "실패") + "  저장한 편성표를 다시 읽으면 같다 (" + files + "개, " + t + "ms)");
        File block = new File(z[0], "막힘");
        block.createNewFile();
        C.dir = block;
        List<Station> few = new ArrayList<Station>();
        for (Station s : kept) if (s.region.equals(Catalog.HOME)) few.add(s);
        boolean show = !few.isEmpty();
        for (String v : pass(few).values()) show &= v.contains("\t[[");
        System.out.println((show ? "통과" : "실패") + "  저장할 수 없어도 편성표는 나온다");
        for (String e : android.util.Log.l) if (!e.startsWith("guide save")) System.out.println(e);
        System.exit(same && show && list * 10 >= l.size() * 8 ? 0 : 1);
    }
}
