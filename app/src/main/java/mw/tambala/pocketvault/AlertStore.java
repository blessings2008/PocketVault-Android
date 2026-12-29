package mw.tambala.pocketvault;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** AIRTELMONEY messages waiting for the web app. Private to the app, kept for a day. */
final class AlertStore {
    private static final long KEEP_MS = 24 * 60 * 60 * 1000L;
    private static final int KEEP_MAX = 50;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("alerts", Context.MODE_PRIVATE);
    }

    private static JSONArray load(Context c) {
        JSONArray fresh = new JSONArray();
        try {
            JSONArray all = new JSONArray(prefs(c).getString("items", "[]"));
            long oldest = System.currentTimeMillis() - KEEP_MS;
            for (int i = Math.max(0, all.length() - KEEP_MAX); i < all.length(); i++) {
                JSONObject item = all.getJSONObject(i);
                if (item.getLong("at") > oldest) fresh.put(item);
            }
        } catch (JSONException ignored) {
            // A damaged list is dropped.
        }
        return fresh;
    }

    private static void save(Context c, JSONArray items) {
        prefs(c).edit().putString("items", items.toString()).apply();
    }

    /** False if this message is already known (notifications are often posted again). */
    static synchronized boolean add(Context c, String text) {
        JSONArray items = load(c);
        try {
            for (int i = 0; i < items.length(); i++) {
                if (items.getJSONObject(i).getString("text").equals(text)) return false;
            }
            items.put(new JSONObject().put("text", text).put("at", System.currentTimeMillis()).put("done", false));
        } catch (JSONException e) {
            return false;
        }
        save(c, items);
        return true;
    }

    static synchronized JSONArray waiting(Context c) {
        JSONArray items = load(c), out = new JSONArray();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && !item.optBoolean("done")) out.put(item);
        }
        return out;
    }

    /** Handled messages stay listed so a repeat notification is not taken as new. */
    static synchronized void done(Context c, String text) {
        JSONArray items = load(c);
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && item.optString("text").equals(text)) {
                try { item.put("done", true); } catch (JSONException ignored) { }
            }
        }
        save(c, items);
    }
}
