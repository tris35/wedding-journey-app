package com.thelegend.staff;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.LinkedHashSet;
import java.util.Set;

/** 只看 TimeTree 的通知，别的 App 一律不看、不存 */
public class Listener extends NotificationListenerService {
    static Runnable onNew;

    @Override
    public void onListenerConnected() {
        StatusBarNotification[] l = getActiveNotifications();
        if (l != null) for (StatusBarNotification n : l) take(n);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) { take(n); }

    private void take(StatusBarNotification n) {
        if (n == null || !BuildConfig.SOURCE.equals(n.getPackageName())) return;
        Notification x = n.getNotification();
        if ((x.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        String s = text(x.extras);
        if (s.isEmpty() || !Box.add(this, n.getKey(), s, n.getPostTime())) return;
        Runnable r = onNew;
        if (r != null) r.run();
        Send.go(this);
    }

    /** 手机把它停掉时，请手机再开回来 */
    @Override
    public void onListenerDisconnected() { requestRebind(new ComponentName(this, Listener.class)); }

    private static String text(Bundle b) {
        Set<String> out = new LinkedHashSet<>();
        for (String k : new String[]{Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT}) add(out, b.getCharSequence(k));
        CharSequence[] lines = b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) for (CharSequence l : lines) add(out, l);
        return String.join("\n", out);
    }

    private static void add(Set<String> out, CharSequence s) {
        String t = s == null ? "" : s.toString().trim();
        if (t.isEmpty()) return;
        for (String o : out) if (o.contains(t)) return;
        out.add(t);
    }
}
