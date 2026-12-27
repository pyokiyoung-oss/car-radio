package com.carradio;

import android.content.*;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.List;

/** 안드로이드 오토가 채널 그림을 가져가는 창구. 읽기만 되고, 아는 채널과 지역의 그림만 준다. */
public class ArtProvider extends ContentProvider {
    static Uri uri(String colors, String kind, String id) {
        return new Uri.Builder().scheme("content").authority("com.carradio.art")
                .appendPath("1-" + colors.replace(',', '-')).appendPath(kind).appendPath(id).build();   // 색이 바뀌면 주소도 바뀌어 새 그림을 받는다
    }

    private List<Station> all;

    @Override public synchronized ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        List<String> p = u.getPathSegments();
        if (!"r".equals(mode) || p.size() != 3) throw new FileNotFoundException();
        String colors = Art.colors(Station.prefs(getContext()).getString("art", "")), id = p.get(2);
        try {
            if (all == null) all = Station.parse(Station.json(getContext()));
            Station st = null;
            int at = -1, n = 0;
            if (p.get(1).equals("s")) { for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(id)) { st = all.get(i); at = i; } }
            else { at = Catalog.regions(all).indexOf(id); n = Catalog.local(all, id).size(); }
            if (at < 0) throw new FileNotFoundException();
            File dir = new File(getContext().getCacheDir(), "art"), f = new File(dir, "1-" + colors.replace(',', '-') + (st != null ? "_s" : "_r") + at + ".png");
            if (!f.exists()) {
                dir.mkdirs();
                File[] old = dir.listFiles();
                if (old != null) for (File o : old) if (!o.getName().startsWith("1-" + colors.replace(',', '-'))) o.delete();
                File tmp = new File(dir, "1-" + colors.replace(',', '-') + ".tmp");
                FileOutputStream o = new FileOutputStream(tmp);
                try { (st != null ? Art.station(st, colors) : Art.region(id, n, colors)).compress(Bitmap.CompressFormat.PNG, 100, o); } finally { o.close(); }
                if (!tmp.renameTo(f)) throw new IOException("rename");
            }
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (FileNotFoundException e) { throw e; }
        catch (Exception e) { throw new FileNotFoundException(String.valueOf(e)); }
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "image/png"; }
    @Override public Cursor query(Uri u, String[] a, String b, String[] c, String d) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String a, String[] b) { return 0; }
    @Override public int update(Uri u, ContentValues v, String a, String[] b) { return 0; }
}
