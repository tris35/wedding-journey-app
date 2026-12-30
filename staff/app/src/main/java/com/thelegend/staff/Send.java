package com.thelegend.staff;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** 把 TimeTree 的预约传去网站。测试时只传单号 9999。没有网络就先留着，有网络再传 */
public class Send extends JobService {
    private static final ExecutorService one = Executors.newSingleThreadExecutor();

    static boolean mine(Parse p) { return p.no.endsWith("9999") && !p.inside; }
    static boolean linked(Context c) { return "1".equals(Box.get(c, "agree")) && !Box.get(c, "token").isEmpty(); }

    /** 现在就传；传不到就请手机有网络时再叫醒 */
    static void go(Context c) {
        Context a = c.getApplicationContext();
        if (linked(a)) one.execute(() -> { if (!all(a)) later(a); });
    }

    private static void later(Context c) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(1, new ComponentName(c, Send.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(30000, JobInfo.BACKOFF_POLICY_LINEAR).build());
    }

    @Override
    public boolean onStartJob(JobParameters p) { one.execute(() -> jobFinished(p, !all(getApplicationContext()))); return true; }
    @Override
    public boolean onStopJob(JobParameters p) { return true; }

    private static boolean all(Context c) {
        if (!linked(c)) return true;
        boolean ok = true, changed = false;
        JSONArray l = Box.all(c);
        for (int i = l.length() - 1; i >= 0; i--) {
            JSONObject x = l.optJSONObject(i);
            if (x == null || !x.optString("st").isEmpty() || x.optLong("t") < Long.parseLong("0" + Box.get(c, "since"))) continue;
            String s = x.optString("s");
            Parse p = Parse.of(s);
            if (!mine(p)) continue;
            try {
                String title = s.split("\n")[0];
                JSONObject r = post("ttup", Box.get(c, "token"), new JSONObject().put("id", hash(s)).put("no", p.no).put("step", p.step).put("title", title.substring(0, Math.min(200, title.length()))).put("date", p.date).put("time", p.time));
                Box.mark(c, s, r.getString("st"));
                changed = true;
            } catch (Refused e) {
                if (e.code == 401) { Box.put(c, "token", ""); changed = true; break; } // 换了手机或断开了
                if (e.code >= 500 || e.code == 429) ok = false; else { Box.mark(c, s, "bad"); changed = true; }
            } catch (Exception e) { ok = false; }
        }
        Runnable r = Listener.onNew;
        if (changed && r != null) r.run();
        return ok;
    }

    /** 输入 6 位号码；空的就是成功 */
    static void join(Context c, String code, java.util.function.Consumer<String> back) {
        one.execute(() -> {
            String err = "";
            try {
                String t = post("ttjoin", "", new JSONObject().put("c", code)).getString("t");
                Box.put(c, "since", String.valueOf(System.currentTimeMillis()));
                Box.put(c, "token", t);
            } catch (Refused e) { err = e.getMessage(); } catch (Exception e) { err = "没有网络，请再试一次"; }
            back.accept(err);
        });
    }

    static final class Refused extends IOException { final int code; Refused(int c, String m) { super(m); code = c; } }

    private static JSONObject post(String path, String token, JSONObject body) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(BuildConfig.BASE + "/api/" + path).openConnection();
        try {
            h.setRequestMethod("POST");
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setInstanceFollowRedirects(false);
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            if (!token.isEmpty()) h.setRequestProperty("Authorization", "Bearer " + token);
            h.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
            int code = h.getResponseCode();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream()) { byte[] k = new byte[4096]; int n; while (in != null && (n = in.read(k)) > 0) b.write(k, 0, n); }
            JSONObject j;
            try { j = new JSONObject(b.toString("UTF-8")); } catch (org.json.JSONException e) { throw new Refused(503, "网站忙，请再试一次"); }
            if (code != 200) throw new Refused(code, j.optString("error", "请再试一次"));
            return j;
        } finally { h.disconnect(); }
    }

    private static String hash(String s) throws Exception {
        StringBuilder b = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))) b.append(String.format("%02x", x));
        return b.toString();
    }
}
