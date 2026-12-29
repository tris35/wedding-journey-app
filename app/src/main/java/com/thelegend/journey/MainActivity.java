package com.thelegend.journey;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.app.NotificationManagerCompat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final Pattern TOK = Pattern.compile("(?:#k=|^weddingjourney://open/|^)([\\w-]{32})$");
    private WebView web;
    private View start;
    private ValueCallback<Uri[]> picking;
    private long back;
    private boolean asking;
    private Runnable later;
    private boolean front;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.main);
        Reminders.channel(this);
        start = findViewById(R.id.start);
        web = findViewById(R.id.web);
        web.setBackgroundColor(0xFFF9F2E8);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Js(), "WJApp");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame() || r.getUrl().toString().startsWith(BuildConfig.BASE + "/")) return false;
                if ("https".equals(r.getUrl().getScheme())) try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) { }
                return true;
            }
            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) panel("没有网络", true);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (picking != null) picking.onReceiveValue(null);
                picking = cb;
                try { startActivityForResult(p.createIntent(), 2); } catch (Exception e) { picking = null; return false; }
                return true;
            }
        });
        findViewById(R.id.go).setOnClickListener(v -> {
            if (!Store.token(this).isEmpty()) { openMine(); return; }
            String t = token(((EditText) findViewById(R.id.link)).getText().toString().trim());
            if (t == null) Toast.makeText(this, "链接不对，请跟顾问拿新的", Toast.LENGTH_LONG).show();
            else use(t);
        });
        findViewById(R.id.blank).setOnClickListener(v -> load(BuildConfig.BASE + "/?try"));
        findViewById(R.id.test).setOnClickListener(v -> { if (allowed()) whenAwake(() -> test(60)); else ask(); });
        if (b == null) handle(getIntent()); else openMine();
    }

    @Override
    protected void onNewIntent(Intent i) { super.onNewIntent(i); if (Intent.ACTION_VIEW.equals(i.getAction())) handle(i); }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        front = true;
        web.postDelayed(this::report, 1500);
        if (asking && allowed()) { asking = false; granted(); }
        if (later != null) { Runnable r = later; later = null; r.run(); web.evaluateJavascript("window.bellNow&&bellNow()", null); }
        Reminders.applySaved(this);
        SyncWorker.start(this);
        if (Store.token(this).isEmpty() && web.getVisibility() != View.VISIBLE) panel("请打开您的专属链接", false);
    }

    @Override
    protected void onPause() { front = false; web.onPause(); super.onPause(); }

    static String token(String s) { Matcher m = TOK.matcher(s == null ? "" : s); return m.find() ? m.group(1) : null; }

    /** 从链接打开就记住这张单；以后打开 App 直接进去 */
    private void handle(Intent i) {
        String u = Intent.ACTION_VIEW.equals(i.getAction()) ? i.getDataString() : null, t = token(u);
        if (t != null) use(t);
        else if (u != null && u.startsWith(BuildConfig.BASE + "/")) load(u); // 员工的链接、测试版
        else openMine();
    }

    private void use(String t) {
        if (!t.equals(Store.token(this))) Reminders.clear(this);
        Store.put(this, "token", t);
        SyncWorker.start(this);
        openMine();
    }

    private void openMine() {
        String t = Store.token(this);
        if (t.isEmpty()) { panel("请打开您的专属链接", false); return; }
        load(BuildConfig.BASE + "/?app=" + System.currentTimeMillis() + "#k=" + t);
        if (!allowed() && !Store.p(this).getBoolean("asked", false)) ask();
        else if (allowed() && !awake() && !Store.p(this).getBoolean("battery", false)) granted(); // 旧手机一开始就允许通知，这里才会问后台
    }

    private void load(String u) { start.setVisibility(View.GONE); web.setVisibility(View.VISIBLE); web.loadUrl(u); }

    private void panel(String title, boolean retry) {
        web.setVisibility(View.GONE);
        start.setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.title)).setText(title);
        findViewById(R.id.link).setVisibility(retry ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.go)).setText(retry ? "再试一次" : "打开");
    }

    private boolean allowed() { return NotificationManagerCompat.from(this).areNotificationsEnabled(); }

    /** 手机准不准 App 在背景运行；不准的话，有些手机一锁屏就不响 */
    private boolean awake() { return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()); }

    @SuppressLint("BatteryLife")
    private boolean askBattery() {
        Store.p(this).edit().putBoolean("battery", true).apply();
        try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); return true; } catch (Exception e) { return false; }
    }

    /** 还没允许后台运行就先问，回来再做 */
    private void whenAwake(Runnable r) { if (!awake() && askBattery()) later = r; else r.run(); }

    private void ringAt(String key, long at) {
        Report.begin(this, at);
        Reminders.alarm(this, key, at);
        web.postDelayed(this::report, at - System.currentTimeMillis() + 3000);
    }

    /** 人回到 App 才显示测试结果 */
    private void report() { if (front) Report.show(this); }

    private void test(int sec) {
        long at = System.currentTimeMillis() + sec * 1000L;
        ringAt(Reminders.TEST, at);
        Toast.makeText(this, (sec == 60 ? "1 分钟" : sec + " 秒") + "后会响，请锁屏", Toast.LENGTH_LONG).show();
    }

    private void ask() {
        boolean before = Store.p(this).getBoolean("asked", false);
        Store.p(this).edit().putBoolean("asked", true).apply();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            && (!before || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        if (allowed()) { granted(); return; }
        asking = true;
        Intent i = Build.VERSION.SDK_INT >= 26 ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
            : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
        startActivity(i);
    }

    /** 允许通知后：请手机不要在背景关掉 App（只问一次） */
    private void granted() {
        Reminders.applySaved(this);
        SyncWorker.start(this);
        web.evaluateJavascript("window.bellNow&&bellNow()", null);
        if (!awake() && !Store.p(this).getBoolean("battery", false)) askBattery();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (code == 1 && allowed()) granted(); }

    @Override
    protected void onActivityResult(int code, int res, Intent d) {
        if (code == 2 && picking != null) { picking.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d)); picking = null; }
    }

    /** 返回键：网页先关弹窗或回上一页；没有了就 2 秒内再按一次离开 */
    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        if (web.getVisibility() != View.VISIBLE) { leave(); return; }
        web.evaluateJavascript("!!(window.appBack&&appBack())", v -> { if (!"true".equals(v)) leave(); });
    }

    private void leave() {
        // 从测试版按返回，回到自己的单
        String u = web.getUrl();
        if (web.getVisibility() == View.VISIBLE && u != null && u.startsWith(BuildConfig.BASE + "/?try") && !Store.token(this).isEmpty()) { openMine(); return; }
        long t = System.currentTimeMillis();
        if (t - back < 2000) { moveTaskToBack(true); return; }
        back = t;
        Toast.makeText(this, "再按一次离开", Toast.LENGTH_SHORT).show();
    }

    /** 网页叫得到的只有这几个 */
    private class Js {
        @JavascriptInterface public String status() { return "{\"ok\":" + allowed() + ",\"battery\":" + awake() + "}"; }
        @JavascriptInterface public void askBattery() { runOnUiThread(() -> whenAwake(() -> { })); }
        @JavascriptInterface public void ask() { runOnUiThread(MainActivity.this::ask); }
        /** 测试版：用真的文字响一次 */
        @JavascriptInterface public void demo(int sec, String title, String body) {
            Store.put(MainActivity.this, "demoT", cut(title, 60));
            Store.put(MainActivity.this, "demoB", cut(body, 300));
            runOnUiThread(() -> whenAwake(() -> ringAt(Reminders.DEMO, System.currentTimeMillis() + Math.max(5, Math.min(60, sec)) * 1000L)));
        }
        private String cut(String s, int n) { return s == null ? "" : s.substring(0, Math.min(n, s.length())); }
        @JavascriptInterface public void test(int sec) { runOnUiThread(() -> whenAwake(() -> MainActivity.this.test(Math.max(5, Math.min(60, sec))))); }
    }
}
