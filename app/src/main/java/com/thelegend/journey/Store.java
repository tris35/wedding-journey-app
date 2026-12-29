package com.thelegend.journey;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** 存在手机里的：专属链接的钥匙、提醒、哪些已经响过 */
final class Store {
    static SharedPreferences p(Context c) { return c.getSharedPreferences("journey", Context.MODE_PRIVATE); }
    static String get(Context c, String k) { return p(c).getString(k, ""); }
    static void put(Context c, String k, String v) { p(c).edit().putString(k, v).apply(); }
    static Set<String> set(Context c, String k) { return new HashSet<>(p(c).getStringSet(k, new HashSet<>())); }
    static void putSet(Context c, String k, Set<String> v) { p(c).edit().putStringSet(k, new LinkedHashSet<>(v)).apply(); }

    static String token(Context c) { return get(c, "token"); }

    /** 这台手机的编号，随机的，跟人没有关系 */
    static synchronized String device(Context c) {
        String d = get(c, "dev");
        if (d.isEmpty()) {
            byte[] b = new byte[16];
            new SecureRandom().nextBytes(b);
            StringBuilder s = new StringBuilder();
            for (byte x : b) s.append(String.format("%02x", x));
            put(c, "dev", d = s.toString());
        }
        return d;
    }
}
