package com.acerting.jibwing;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** The voice brains a server offered last time, kept on the phone: the next one can be chosen before connecting,
 *  even with no network (on the metro). A connection replaces them with what the server offers now. */
final class Brains {
    private static final String STORE = "brains", SERVER = "server", LIST = "list", PICKED = "picked", PICKED_LABEL = "picked_label";

    private Brains() {}

    static List<Gateway.Brain> parse(JSONArray list) throws JSONException {
        List<Gateway.Brain> brains = new ArrayList<>();
        for (int index = 0; index < list.length(); index++) brains.add(new Gateway.Brain(list.getJSONObject(index)));
        return List.copyOf(brains);
    }

    /** Keeps what {@code server} (its pairing URL) offers now, in place of an earlier list. */
    static void save(Context context, String server, JSONArray list) {
        store(context).edit().putString(SERVER, server).putString(LIST, list.toString()).putInt("protocol",BuildConfig.PROTOCOL_VERSION).apply();
    }

    /** What {@code server} offered last time; empty when this phone never connected to it. */
    static List<Gateway.Brain> saved(Context context, String server) {
        SharedPreferences store = store(context);
        if (!server.equals(store.getString(SERVER, ""))||store.getInt("protocol",0)!=BuildConfig.PROTOCOL_VERSION) return List.of();
        try {
            return parse(new JSONArray(store.getString(LIST, "[]")));
        } catch (JSONException error) {
            throw new IllegalStateException("The saved voice brains are unreadable: connect once to get them again", error);
        }
    }

    /** Forgets the server's brains and the one picked among them. */
    static void forget(Context context) { store(context).edit().clear().apply(); }

    /** The id of the brain picked for the next conversation; empty while none was picked. The screen and the server
     *  connection (which has the custom instructions checked by that brain's provider) both read it. */
    static String picked(Context context) { return store(context).getString(PICKED, ""); }

    /** The picked brain's label when it was picked, to name it once the server no longer offers it. */
    static String pickedLabel(Context context) { return store(context).getString(PICKED_LABEL, picked(context)); }

    static void pick(Context context, String id, String label) {
        store(context).edit().putString(PICKED, id).putString(PICKED_LABEL, label).apply();
    }

    private static SharedPreferences store(Context context) { return context.getSharedPreferences(STORE, Context.MODE_PRIVATE); }

    /** The brain picked for the next conversation among {@code offered}: the server's first while none was picked;
     *  null when the pick is no longer offered, since it is never swapped for another one silently. */
    static Gateway.Brain chosen(List<Gateway.Brain> offered, String picked) {
        if (offered.isEmpty()) return null;
        if (picked.isEmpty()) return offered.get(0);
        for (Gateway.Brain brain : offered) if (brain.id.equals(picked)) return brain;
        return null;
    }
}
