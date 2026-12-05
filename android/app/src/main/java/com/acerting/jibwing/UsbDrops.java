package com.acerting.jibwing;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/** How often the USB link to the Pocket broke lately. A long cable drops it (about 2 m did, 2026-11-28) where a short
 *  one stays steady: a link that keeps breaking says so when it ends. */
final class UsbDrops {
    static final long WINDOW_MS = 60 * 60 * 1000L;
    static final int UNSTABLE = 2;
    static final String NOTICE = "The USB connection keeps dropping. Long cables were tested and drop the Pocket: "
        + "use a short data cable for a steady connection.";
    private static final String STORE = "usb-drops", KEY = "times";

    private UsbDrops() {}

    /** The drop times still inside the window before {@code now}, oldest first, then {@code now}. */
    static List<Long> record(List<Long> previous, long now) {
        List<Long> kept = new ArrayList<>();
        for (long at : previous) if (at <= now && now - at < WINDOW_MS) kept.add(at);
        kept.add(now);
        return kept;
    }

    static boolean unstable(List<Long> drops) { return drops.size() >= UNSTABLE; }

    static String encode(List<Long> drops) {
        StringBuilder text = new StringBuilder();
        for (long at : drops) text.append(text.length() == 0 ? "" : ",").append(at);
        return text.toString();
    }

    static List<Long> decode(String text) {
        List<Long> drops = new ArrayList<>();
        if (text.isEmpty()) return drops;
        for (String part : text.split(",")) drops.add(Long.parseLong(part));
        return drops;
    }

    /** Counts this drop (kept on the phone across sessions) and returns the failure to report, with the cable
     *  notice when the link broke again within the hour. */
    static IllegalStateException dropped(Context context, Exception error) {
        android.content.SharedPreferences store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        List<Long> drops = record(decode(store.getString(KEY, "")), System.currentTimeMillis());
        store.edit().putString(KEY, encode(drops)).apply();
        android.util.Log.w("Jibwing", "USB link dropped (" + drops.size() + " in the last hour)");
        String message = error.getMessage() == null ? "Pocket USB link failed" : error.getMessage();
        return new IllegalStateException(unstable(drops) ? message + ". " + NOTICE : message, error);
    }
}
