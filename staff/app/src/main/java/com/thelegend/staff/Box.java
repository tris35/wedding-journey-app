package com.thelegend.staff;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 收到的通知，只存在这台手机，最多 100 条 */
final class Box {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("box", Context.MODE_PRIVATE); }

    static synchronized JSONArray all(Context c) {
        try { return new JSONArray(p(c).getString("list", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    static String get(Context c, String k) { return p(c).getString(k, ""); }
    static synchronized void put(Context c, String k, String v) { p(c).edit().putString(k, v).commit(); }

    /** 记下这一条的上传结果 */
    static synchronized void mark(Context c, String text, String st) {
        try {
            JSONArray l = all(c);
            for (int i = 0; i < l.length(); i++) if (l.getJSONObject(i).getString("s").equals(text)) l.getJSONObject(i).put("st", st);
            p(c).edit().putString("list", l.toString()).commit();
        } catch (JSONException ignored) { }
    }

    /** 同一个通知、同样的字只存一次 */
    static synchronized boolean add(Context c, String key, String text, long t) {
        try {
            JSONArray old = all(c), now = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject x = old.getJSONObject(i);
                if (x.getString("s").equals(text) && (x.getString("k").equals(key) || Math.abs(x.getLong("t") - t) < 60000)) return false;
            }
            now.put(new JSONObject().put("k", key).put("s", text).put("t", t));
            for (int i = 0; i < old.length() && i < 99; i++) now.put(old.get(i));
            p(c).edit().putString("list", now.toString()).apply();
            return true;
        } catch (JSONException e) { return false; }
    }
}
