package com.thelegend.journey;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 提醒存在手机里，用手机自己的闹钟响：锁屏、没有网络也会响 */
final class Reminders {
    static final String CHANNEL = "reminders", TEST = "test", DEMO = "demo";
    private static PowerManager.WakeLock light;

    private static PendingIntent pi(Context c, String key) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction("com.thelegend.journey.RING").setData(Uri.fromParts("wj", key, null)).putExtra("key", key).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void alarm(Context c, String key, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        // 24 小时内要响的，用跟起床闹钟同一级的，手机省电也不会挡（上面会有小闹钟图标）
        if (exact && at - System.currentTimeMillis() < 86400000L) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)), pi(c, key));
        else if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, key));
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, key));
    }

    /** 照名单排闹钟：新的排上，改了或没有了的取消，已经过了 12 点才填的马上响 */
    static synchronized void apply(Context c, JSONArray items) throws JSONException {
        Set<String> old = Store.set(c, "keys"), now = new HashSet<>(), rung = Store.set(c, "rung");
        Store.put(c, "items", items.toString());
        long t = System.currentTimeMillis();
        for (int i = 0; i < items.length(); i++) {
            JSONObject x = items.getJSONObject(i);
            String key = x.getString("key");
            if (rung.contains(key) || t >= x.getLong("end")) continue;
            if (t < x.getLong("at")) { alarm(c, key, x.getLong("at")); now.add(key); }
            else ring(c, key);
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (String k : old) if (!now.contains(k)) am.cancel(pi(c, k));
        Store.putSet(c, "keys", now);
    }

    static void applySaved(Context c) {
        String s = Store.get(c, "items");
        if (!s.isEmpty()) try { apply(c, new JSONArray(s)); } catch (JSONException ignored) { }
    }

    static synchronized void clear(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (String k : Store.set(c, "keys")) am.cancel(pi(c, k));
        Store.p(c).edit().remove("token").remove("items").remove("keys").remove("rung").remove("done").apply();
    }

    /** 每个提醒只响一次；名单里已经没有的不响 */
    static synchronized void ring(Context c, String key) {
        if (key.equals(TEST)) {
            long late = Report.late(c);
            Report.rang(c);
            show(c, key, "温馨提醒🥰", "测试成功，" + (late < 5 ? "准时响" : "手机迟了 " + late + " 秒才响"));
            return;
        }
        if (key.equals(DEMO)) { Report.rang(c); show(c, key, Store.get(c, "demoT"), Store.get(c, "demoB")); return; }
        Set<String> rung = Store.set(c, "rung");
        if (rung.contains(key)) return;
        try {
            JSONArray items = new JSONArray(Store.get(c, "items"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject x = items.getJSONObject(i);
                if (!key.equals(x.getString("key"))) continue;
                if (System.currentTimeMillis() >= x.getLong("end")) return;
                if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return; // 顾客还没允许，允许后再响
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("Asia/Kuala_Lumpur"));
                show(c, key, x.getString("title"), x.getString(x.getString("day").equals(f.format(new Date())) ? "late" : "body"));
                rung.add(key);
                Store.putSet(c, "rung", rung);
                Set<String> done = Store.set(c, "done");
                done.add(key);
                Store.putSet(c, "done", done);
                return;
            }
        } catch (JSONException ignored) { }
    }

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "预约提醒", NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);
        ch.setLockscreenVisibility(NotificationCompat.VISIBILITY_PUBLIC);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    private static void show(Context c, String key, String title, String body) {
        channel(c);
        PendingIntent tap = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_bell).setColor(0xFFA5742A)
            .setContentTitle(title).setContentText(body).setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL).setAutoCancel(true).setContentIntent(tap);
        // 测试的每次都是新的一条
        try { NotificationManagerCompat.from(c).notify(key, key.equals(TEST) || key.equals(DEMO) ? (int) (System.currentTimeMillis() / 1000) : 1, b.build()); wake(c); } catch (SecurityException ignored) { }
    }

    /** 锁屏时把屏幕亮起来几秒，让人看到通知（不会解锁） */
    @SuppressWarnings("deprecation")
    private static void wake(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        if (pm.isInteractive() || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        try { (light = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "journey:ring")).acquire(6000); } catch (RuntimeException ignored) { }
    }
}
