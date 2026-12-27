package com.carradio;

import java.util.*;

/** 안드로이드 오토에 보여 줄 채널 묶음과 음성 검색. 화면(index.html)의 order()와 같은 규칙을 쓴다. */
final class Catalog {
    static final String HOME = "수도권";

    /** 지역 이름들, 목록에 나온 순서대로. */
    static List<String> regions(List<Station> all) {
        Set<String> out = new LinkedHashSet<String>();
        for (Station s : all) out.add(s.region);
        return new ArrayList<String>(out);
    }

    private static final String[][] AREAS = {{"수도권", "수도권"}, {"강원", "춘천", "원주", "강릉"}, {"충청", "대전·세종", "청주", "충주"},
            {"전라", "광주", "전주", "목포", "여수·순천"}, {"경상", "부산", "대구", "울산", "창원", "진주", "포항", "안동"}, {"제주", "제주"}};

    static String area(String region) {
        for (String[] a : AREAS) if (Arrays.asList(a).subList(1, a.length).contains(region)) return a[0];
        return "그 밖";
    }

    /** 차 화면용 지역 순서: 가까운 곳끼리 모은다. */
    static List<String> grouped(List<Station> all) {
        List<String> left = regions(all), out = new ArrayList<String>();
        for (String[] a : AREAS) for (int i = 1; i < a.length; i++) if (left.remove(a[i])) out.add(a[i]);
        out.addAll(left);
        return out;
    }

    /** 앱의 채널 순서: 즐겨찾기 먼저, 그다음 내 지역. 이전/다음도 이 순서로 돈다. */
    static List<Station> order(List<Station> all, String favs, String region) {
        Set<Station> out = new LinkedHashSet<Station>(favs(all, favs));
        out.addAll(local(all, region));
        return new ArrayList<Station>(out);
    }

    /** 한 지역의 채널. 지방에는 전국 공통 채널을 덧붙인다. */
    static List<Station> local(List<Station> all, String region) {
        List<Station> out = new ArrayList<Station>();
        boolean music = false;
        for (Station s : all) if (s.region.equals(region)) {
            out.add(s);
            if (s.org.equals("CBS") && s.name.equals("음악FM")) music = true;
        }
        if (!region.equals(HOME)) for (Station s : all) if (s.everywhere && !(music && s.id.equals("cbsmusic"))) out.add(s);
        return out;
    }

    static List<Station> favs(List<Station> all, String ids) {
        List<Station> out = new ArrayList<Station>();
        for (String f : ids.split(",")) for (Station s : all) if (s.id.equals(f)) out.add(s);
        return out;
    }

    static String city(Station s) { return s.region.equals(HOME) ? "서울" : s.region.split("·")[0]; }

    private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[\\s·]", ""); }

    /** 말한 내용과 가장 잘 맞는 채널. 점수가 같으면 앞쪽(즐겨찾기, 내 지역)을 고른다. 없으면 null. */
    static Station search(List<Station> first, List<Station> all, String query) {
        String q = plain(query);
        if (q.isEmpty()) return null;
        Set<Station> in = new LinkedHashSet<Station>(first);
        in.addAll(all);
        Station best = null;
        int top = 0;
        for (Station s : in) {
            String org = plain(s.org), name = plain(s.name);
            int n = 0;
            if (q.contains(s.freq)) n += 4;
            if (q.contains(name)) n += 3;
            else if (q.length() > 1 && (org + name).contains(q)) n += 3;
            if (q.contains(org)) n += 2;
            if (n > 0) for (String c : s.region.split("·")) if (q.contains(c)) { n += 3; break; }
            if (n > 0 && s.region.equals(HOME) && q.contains("서울")) n += 3;
            if (n > top) { top = n; best = s; }
        }
        return best;
    }
}
