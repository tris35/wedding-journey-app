package com.thelegend.journey;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String key = i.getStringExtra("key");
        if (key == null) { Reminders.applySaved(c); SyncWorker.start(c); return; } // 重开机、更新后
        Reminders.ring(c, key);
        if (!key.equals(Reminders.TEST) && !key.equals(Reminders.DEMO)) SyncWorker.now(c); // 告诉服务器已经通知了
    }
}
