package com.thelegend.journey;

import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.core.app.NotificationManagerCompat;

/** 测试完打开 App，写清楚有没有响、哪一个设定挡住（只显示在手机上，不会送出去） */
final class Report {
    static void begin(Context c, long at) { Store.p(c).edit().putLong("testAt", at).putBoolean("testSeen", false).remove("testRang").remove("testOff").apply(); }

    static void rang(Context c) {
        Store.p(c).edit().putLong("testRang", System.currentTimeMillis()).putBoolean("testOff", !c.getSystemService(PowerManager.class).isInteractive()).apply();
    }

    /** 晚了几秒 */
    static long late(Context c) { long n = System.currentTimeMillis(); return Math.max(0, (n - Store.p(c).getLong("testAt", n)) / 1000); }

    static void show(Context c) {
        SharedPreferences p = Store.p(c);
        long at = p.getLong("testAt", 0), rang = p.getLong("testRang", 0);
        if (at == 0 || p.getBoolean("testSeen", true) || System.currentTimeMillis() < at + 1000) return;
        p.edit().putBoolean("testSeen", true).apply();
        long s = Math.max(0, (rang - at) / 1000);
        StringBuilder b = new StringBuilder();
        b.append("闹钟：").append(rang == 0 ? "没有响" : (s < 5 ? "准时响了" : "迟了 " + s + " 秒") + (p.getBoolean("testOff", false) ? "（锁屏时）" : "（屏幕亮着时）"));
        b.append("\n通知：").append(NotificationManagerCompat.from(c).areNotificationsEnabled() ? "允许" : "没允许");
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = nm.getNotificationChannel(Reminders.CHANNEL);
            int i = ch == null ? -1 : ch.getImportance();
            b.append("\n预约提醒：").append(i < 0 ? "没有" : i == 0 ? "被关掉" : i < 3 ? "静音" : i == 3 ? "有声音，不弹出" : "有声音，会弹出");
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        b.append("\n准时闹钟：").append(Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms() ? "允许" : "没允许");
        b.append("\n后台运行：").append(c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName()) ? "允许" : "没允许");
        b.append("\n勿扰：").append(nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL ? "开着" : "没开");
        AudioManager a = c.getSystemService(AudioManager.class);
        int m = a.getRingerMode();
        b.append("\n手机声音：").append(m == AudioManager.RINGER_MODE_SILENT ? "静音" : m == AudioManager.RINGER_MODE_VIBRATE ? "只震动" : "开着").append("，通知音量 ").append(a.getStreamVolume(AudioManager.STREAM_NOTIFICATION)).append("/").append(a.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION));
        try { b.append("\n锁屏显示通知：").append(Settings.Secure.getInt(c.getContentResolver(), "lock_screen_show_notifications") == 1 ? "开着" : "关掉了"); } catch (Exception ignored) { }
        b.append("\n手机：").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("，Android ").append(Build.VERSION.RELEASE).append("\nApp：").append(BuildConfig.VERSION_NAME);
        new AlertDialog.Builder(c, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).setTitle("测试结果").setMessage(b).setPositiveButton("知道了", null).show();
    }
}
