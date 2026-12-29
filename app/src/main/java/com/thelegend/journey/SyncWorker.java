package com.thelegend.journey;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** 每 15 分钟向服务器拿最新的提醒。排好的闹钟不靠这个，没有网络照样响 */
public class SyncWorker extends Worker {
    public SyncWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    private static Constraints net() { return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(); }

    static void now(Context c) {
        WorkManager.getInstance(c).enqueueUniqueWork("now", ExistingWorkPolicy.REPLACE, new OneTimeWorkRequest.Builder(SyncWorker.class).setConstraints(net()).build());
    }

    static void start(Context c) {
        if (Store.token(c).isEmpty()) return;
        now(c);
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("sync", ExistingPeriodicWorkPolicy.KEEP, new PeriodicWorkRequest.Builder(SyncWorker.class, 15, TimeUnit.MINUTES).setConstraints(net()).build());
    }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        String token = Store.token(c);
        if (token.isEmpty()) return Result.success();
        HttpURLConnection h = null;
        try {
            Set<String> done = Store.set(c, "done");
            h = (HttpURLConnection) new URL(BuildConfig.BASE + "/api/upcoming").openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setInstanceFollowRedirects(false);
            h.setUseCaches(false);
            h.setRequestProperty("Authorization", "Bearer " + token);
            h.setRequestProperty("X-Dev", Store.device(c));
            h.setRequestProperty("X-Ok", NotificationManagerCompat.from(c).areNotificationsEnabled() ? "1" : "0");
            h.setRequestProperty("X-Done", String.join(",", done));
            int code = h.getResponseCode();
            if (!token.equals(Store.token(c))) return Result.retry(); // 途中换了链接
            if (code == 401) { Reminders.clear(c); return Result.success(); } // 链接换了，或者单已经删掉
            if (code != 200) return Result.retry();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            try (InputStream in = h.getInputStream()) { while ((n = in.read(b)) > 0) buf.write(b, 0, n); }
            JSONObject j = new JSONObject(buf.toString("UTF-8"));
            synchronized (Reminders.class) {
                Set<String> left = Store.set(c, "done");
                left.removeAll(done);
                Store.putSet(c, "done", left);
                Reminders.apply(c, j.getJSONArray("items"));
                if (!Store.set(c, "done").isEmpty()) return Result.retry(); // 刚刚补响的，等一下回报
            }
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
