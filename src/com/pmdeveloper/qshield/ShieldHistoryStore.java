package com.pmdeveloper.qshield;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Local privacy-safe export ledger (stores only filename, masked count, style, and timestamp).
 */
public final class ShieldHistoryStore {
    private static final String PREFS = "qshield_history_prefs";
    private static final String KEY_ITEMS = "items_json";
    private static final int MAX_ITEMS = 30;

    public static class Entry {
        public String name;
        public int boxesCount;
        public int style;
        public String uriString;
        public String timeLabel;
    }

    private ShieldHistoryStore() {}

    public static List<Entry> list(Context ctx) {
        List<Entry> out = new ArrayList<>();
        if (ctx == null) return out;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_ITEMS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = new Entry();
                e.name = o.optString("name", "qshield_export.jpg");
                e.boxesCount = o.optInt("boxes", 0);
                e.style = o.optInt("style", 0);
                e.uriString = o.optString("uri", "");
                e.timeLabel = o.optString("time", "");
                out.add(e);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void add(Context ctx, String name, int boxesCount, int style, String uriString) {
        if (ctx == null) return;
        List<Entry> current = list(ctx);
        Entry e = new Entry();
        e.name = name;
        e.boxesCount = boxesCount;
        e.style = style;
        e.uriString = uriString != null ? uriString : "";
        e.timeLabel = new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date());
        current.add(0, e);
        if (current.size() > MAX_ITEMS) {
            current = current.subList(0, MAX_ITEMS);
        }
        save(ctx, current);
    }

    public static void clear(Context ctx) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_ITEMS, "[]").apply();
    }

    private static void save(Context ctx, List<Entry> items) {
        JSONArray arr = new JSONArray();
        try {
            for (Entry e : items) {
                JSONObject o = new JSONObject();
                o.put("name", e.name);
                o.put("boxes", e.boxesCount);
                o.put("style", e.style);
                o.put("uri", e.uriString);
                o.put("time", e.timeLabel);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_ITEMS, arr.toString()).apply();
    }
}
