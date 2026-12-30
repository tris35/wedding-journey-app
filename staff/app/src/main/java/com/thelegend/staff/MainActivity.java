package com.thelegend.staff;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final int INK = 0xFF3A2A1C, GOLD = 0xFF8F6420, ORANGE = 0xFFC2560C, GREEN = 0xFF3D6B3F, RED = 0xFFB3261E, SOFT = 0xFF6A5A4A;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setFitsSystemWindows(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(24), dp(18), dp(40));
        s.addView(box);
        setContentView(s);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Listener.onNew = () -> runOnUiThread(this::draw);
        if (allowed()) NotificationListenerService.requestRebind(new ComponentName(this, Listener.class));
        draw();
        Send.go(this);
    }

    @Override
    protected void onPause() { Listener.onNew = null; super.onPause(); }

    private boolean allowed() {
        ComponentName me = new ComponentName(this, Listener.class);
        if (Build.VERSION.SDK_INT >= 27) return getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(me);
        String l = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return l != null && l.contains(me.flattenToString());
    }

    private boolean timetree() { try { getPackageManager().getPackageInfo("works.jubilee.timetree", 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }

    private void draw() {
        box.removeAllViews();
        text(box, "TimeTree 手机", 28, INK, true);
        if (!"1".equals(Box.get(this, "agree"))) { ask(); return; }
        if (!allowed()) {
            text(box, "先允许这个 App 读通知。它只看 TimeTree 的。", 16, SOFT, false);
            button("去允许", true, v -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
            if (Build.VERSION.SDK_INT >= 33) {
                text(box, "如果按不到「婚纱旅程 员工」：打开 App 信息，按右上角 ⋮，选「允许受限制的设置」，再回来按「去允许」。", 15, SOFT, false);
                button("打开 App 信息", false, v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
            }
            return;
        }
        if (!timetree() && !BuildConfig.DEBUG) text(box, "这台手机没有装 TimeTree", 16, RED, true);
        if (Send.linked(this)) text(box, "✅ 已连接", 20, GREEN, true); else pair();
        JSONArray l = Box.all(this);
        if (l.length() == 0) { text(box, "等 TimeTree 有新通知，就会出现在这里。", 16, SOFT, false); return; }
        button("复制全部", false, v -> copy(l));
        for (int i = 0; i < l.length(); i++) try { card(l.getJSONObject(i)); } catch (JSONException ignored) { }
    }

    /** 先讲清楚读什么、传什么，同意了才继续 */
    private void ask() {
        text(box, "这个 App 会读这台手机的 TimeTree 通知：标题（单号、事项、顾客名字）、日期和时间。", 17, INK, false);
        text(box, "同意后，会用加密连线传去公司的「婚纱旅程」网站，用来自动填日期和提醒顾客。公司员工看得到。", 17, INK, false);
        text(box, "现在是测试：只传单号 9999。其他 TimeTree 通知只留在这台手机。别的 App 的通知一律不看。", 17, RED, true);
        button("同意", true, v -> { Box.put(this, "agree", "1"); draw(); });
        button("拒绝", false, v -> finish());
    }

    private void pair() {
        text(box, "输入 6 位号码", 18, INK, true);
        android.widget.EditText e = new android.widget.EditText(this);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        e.setTextSize(30); e.setGravity(Gravity.CENTER); e.setTextColor(ORANGE); e.setContentDescription("6 位号码");
        box.addView(e, new LinearLayout.LayoutParams(-1, dp(72)));
        button("连接", true, v -> {
            v.setEnabled(false);
            Send.join(this, e.getText().toString().trim(), err -> runOnUiThread(() -> { v.setEnabled(true); if (err.isEmpty()) draw(); else Toast.makeText(this, err, Toast.LENGTH_LONG).show(); }));
        });
    }

    private void card(JSONObject x) throws JSONException {
        String s = x.getString("s");
        Parse p = Parse.of(s);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setBackground(shape(0xFFFFFDF8, 0xFFD9C39A, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        box.addView(c, lp);
        text(c, when(x.getLong("t")), 13, SOFT, false);
        if (p.inside) text(c, "内部的事，不发给顾客", 15, SOFT, true);
        else {
            text(c, p.ready() ? "认到了" : "还缺资料", 15, p.ready() ? GREEN : RED, true);
            row(c, "单号", p.no); row(c, "事项", p.step); row(c, "日期", p.date); row(c, "时间", p.time);
        }
        String st = x.optString("st"); // 上传的结果
        String say = !st.isEmpty() ? (st.equals("ok") ? "✅ 已填好" : st.equals("name") ? "⚠️ 名字不一样，去「要处理」" : st.equals("none") ? "⚠️ 没有这位顾客，去「要处理」" : st.equals("time") ? "⚠️ 没有日期或时间" : st.equals("step") ? "⚠️ 认不到事项" : "⚠️ 传不到") : !Send.mine(p) ? "测试时不上传" : Send.linked(this) ? "等着上传" : "";
        if (!say.isEmpty()) text(c, say, 16, st.equals("ok") ? GREEN : st.isEmpty() ? SOFT : RED, true);
        text(c, "原文\n" + s, 14, SOFT, false);
    }

    private void row(LinearLayout to, String k, String v) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, dp(6), 0, 0);
        TextView a = view(k, 16, INK, false), b = view(v.isEmpty() ? "没有写" : v, 17, v.isEmpty() ? RED : ORANGE, true);
        r.addView(a, new LinearLayout.LayoutParams(dp(60), -2));
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        to.addView(r);
    }

    private TextView view(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setLineSpacing(0, 1.25f);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private void text(LinearLayout to, String s, int sp, int color, boolean bold) { TextView t = view(s, sp, color, bold); t.setPadding(0, dp(6), 0, dp(4)); to.addView(t); }

    private void button(String s, boolean main, View.OnClickListener f) {
        TextView t = view(s, 17, main ? 0xFFFFFFFF : GOLD, true);
        t.setGravity(Gravity.CENTER); t.setMinHeight(dp(52)); t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setBackground(shape(main ? GOLD : 0xFFFFFDF8, GOLD, 26)); t.setClickable(true); t.setFocusable(true); t.setOnClickListener(f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12); lp.bottomMargin = dp(8);
        box.addView(t, lp);
    }
    private GradientDrawable shape(int fill, int line, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setStroke(dp(1), line); g.setCornerRadius(dp(r)); return g; }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void open(Intent i) { try { startActivity(i); } catch (Exception e) { Toast.makeText(this, "打不开，请去手机设定里找", Toast.LENGTH_LONG).show(); } }
    private static String when(long t) { SimpleDateFormat f = new SimpleDateFormat("M月d日 HH:mm", Locale.US); f.setTimeZone(TimeZone.getTimeZone("Asia/Kuala_Lumpur")); return f.format(new Date(t)) + " 收到"; }

    private void copy(JSONArray l) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.length() && i < 20; i++) try { b.append(when(l.getJSONObject(i).getLong("t"))).append('\n').append(l.getJSONObject(i).getString("s")).append("\n\n"); } catch (JSONException ignored) { }
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("TimeTree", b.toString().trim()));
        Toast.makeText(this, "复制好了", Toast.LENGTH_SHORT).show();
    }
}
