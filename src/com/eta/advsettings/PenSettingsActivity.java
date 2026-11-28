package com.eta.advsettings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** 触控笔详情页：电量读数 + 弹窗偏好 + 测试与权限。 */
public class PenSettingsActivity extends Activity {

    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView reading;
    private TextView sub;
    private TextView hint;
    private TextView diag;
    private TextView toggle;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            update();
            h.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);
        Ui.header(this, p, "高级设置", "触控笔", "电量提示 · 吸附弹窗 · 摘下提醒");
        LinearLayout root = p.root;

        // ── 电量：页面里唯一的象牙面板 ──
        LinearLayout panel = Ui.ivoryPanel(this);

        TextView pLabel = Ui.label(this, "Battery");
        pLabel.setTextColor(Deco.ANTIQUE);
        panel.addView(pLabel);

        reading = Ui.strong(this, "—", 64, Deco.MIDNIGHT);
        reading.setGravity(Gravity.CENTER);
        reading.setLetterSpacing(0.02f);
        reading.setPadding(0, Ui.dp(this, 8), 0, 0);
        panel.addView(reading);

        sub = Ui.body(this, "手写笔", 13, 0x991A1A2E);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 10), 0, 0);
        panel.addView(sub);

        View mark = new View(this);
        mark.setBackgroundColor(Deco.ANTIQUE);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Math.max(1, Ui.dp(this, 1)));
        mlp.topMargin = Ui.dp(this, 20);
        panel.addView(mark, mlp);

        LinearLayout.LayoutParams plp = Ui.panelLp(this, 640);
        plp.bottomMargin = Ui.dp(this, 18);
        root.addView(panel, plp);

        diag = Ui.text(this, "", 12, Deco.IVORY_28);
        diag.setGravity(Gravity.CENTER);
        diag.setLineSpacing(Ui.dp(this, 4), 1f);
        diag.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        root.addView(diag);

        // ── 弹窗偏好 ──
        Ui.sectionLabel(this, root, "弹窗");

        final TextView stayLabel = Ui.strong(this, "", 14, Deco.IVORY);
        styleFieldLabel(stayLabel);
        root.addView(stayLabel);

        SeekBar stay = Ui.seek(this);
        stay.setMax(9);
        int cur = getPrefs().getInt("duration_sec", 3);
        if (cur < 1) cur = 1;
        if (cur > 10) cur = 10;
        stay.setProgress(cur - 1);
        stayLabel.setText("停留时长 · " + cur + " 秒");
        stay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pv, boolean fromUser) {
                int sec = pv + 1;
                stayLabel.setText("停留时长 · " + sec + " 秒");
                getPrefs().edit().putInt("duration_sec", sec).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(stay, Ui.fieldLp(this));

        final TextView topLabel = Ui.strong(this, "", 14, Deco.IVORY);
        styleFieldLabel(topLabel);
        topLabel.setPadding(0, Ui.dp(this, 20), 0, 0);
        root.addView(topLabel);

        SeekBar topBar = Ui.seek(this);
        topBar.setMax(40);
        int topCur = getPrefs().getInt("top_margin_dp", 0);
        if (topCur < 0) topCur = 0;
        if (topCur > 40) topCur = 40;
        topBar.setProgress(topCur);
        topLabel.setText("距顶距离 · " + topCur + " dp");
        topBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pv, boolean fromUser) {
                topLabel.setText("距顶距离 · " + pv + " dp");
                getPrefs().edit().putInt("top_margin_dp", pv).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(topBar, Ui.fieldLp(this));

        View detach = Ui.checkRow(this, "摘下笔时提示「已取下」",
                getPrefs().getBoolean("detach_hint", false), new Ui.Toggle() {
                    @Override public void onChecked(boolean checked) {
                        getPrefs().edit().putBoolean("detach_hint", checked).apply();
                    }
                });
        LinearLayout.LayoutParams dlp = Ui.full(this);
        dlp.topMargin = Ui.dp(this, 18);
        dlp.bottomMargin = Ui.dp(this, 20);
        root.addView(detach, dlp);

        toggle = Ui.cta(this, "开启吸附弹窗");
        Ui.click(toggle, new Runnable() {
            @Override public void run() { setEnabled(!isEnabled()); }
        });
        root.addView(toggle, actionLp(14));

        hint = Ui.body(this, "", 12, Deco.IVORY_45);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        root.addView(hint);

        // ── 测试与权限 ──
        Ui.sectionLabel(this, root, "测试与权限");

        root.addView(button("试一下吸附弹窗", new Runnable() {
            @Override public void run() { sendTest("test"); }
        }), actionLp(10));
        root.addView(button("试一下取下提示", new Runnable() {
            @Override public void run() { sendTest("test_detach"); }
        }), actionLp(10));
        root.addView(button("悬浮窗权限", new Runnable() {
            @Override public void run() {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(PenSettingsActivity.this)) {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Throwable ignored) {
                    }
                } else {
                    hint.setText("悬浮窗权限已具备。");
                }
            }
        }), actionLp(10));
        root.addView(button("通知权限", new Runnable() {
            @Override public void run() {
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                } else {
                    hint.setText("当前系统无需单独申请通知权限。");
                }
            }
        }), actionLp(10));

        Ui.footer(this, p, "Art Deco · Control Panel");
        setContentView(p.scroll);
    }

    private void styleFieldLabel(TextView v) {
        v.setGravity(Gravity.CENTER);
        v.setLetterSpacing(0.08f);
        v.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
    }

    private TextView button(String text, final Runnable action) {
        TextView v = Ui.cta(this, text);
        Ui.click(v, action);
        return v;
    }

    private LinearLayout.LayoutParams actionLp(float bottomDp) {
        LinearLayout.LayoutParams lp = Ui.actionLp(this);
        lp.bottomMargin = Ui.dp(this, bottomDp);
        return lp;
    }

    private void sendTest(String action) {
        Intent s = new Intent(this, PencilService.class);
        s.putExtra("action", action);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(s);
        } else {
            startService(s);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        h.removeCallbacks(refresh);
        h.post(refresh);
    }

    @Override protected void onPause() {
        h.removeCallbacks(refresh);
        super.onPause();
    }

    private SharedPreferences getPrefs() {
        return getSharedPreferences(PencilService.PREFS, Context.MODE_PRIVATE);
    }

    private boolean isEnabled() {
        return getPrefs().getBoolean("enabled", false);
    }

    private void setEnabled(boolean on) {
        getPrefs().edit().putBoolean("enabled", on).apply();
        Intent s = new Intent(this, PencilService.class);
        if (on) {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                hint.setText("还没有悬浮窗权限，先点「悬浮窗权限」授予，否则弹窗会被系统拦下。");
            }
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(s);
            } else {
                startService(s);
            }
        } else {
            stopService(s);
        }
        update();
    }

    private void update() {
        int present = PencilService.readIntDirect(PencilService.SYS_DIR + "present");
        int cap = PencilService.readIntDirect(PencilService.SYS_DIR + "capacity");
        String model = PencilService.readStrDirect(PencilService.SYS_DIR + "model_name");
        String status = PencilService.readStrDirect(PencilService.SYS_DIR + "status");

        if (cap >= 0) {
            Ui.put(reading, cap + "%", true);
            Ui.put(sub, (model == null ? "手写笔" : model)
                    + (present == 1 ? " · 已吸附" : " · 未在机身")
                    + (status == null ? "" : " · " + status), false);
        } else {
            Ui.put(reading, "—", true);
            Ui.put(sub, "读不到笔的电量节点", false);
        }

        String dc = present == -2 || cap == -2
                ? "直读 sysfs 被拒绝，将自动尝试通过 su 读取"
                : "sysfs 直读正常";
        boolean ov = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        Ui.put(diag, "节点 /sys/class/power_supply/m-pencil\n"
                + dc + " · 悬浮窗" + (ov ? "已授权" : "未授权"), false);

        Ui.put(toggle, isEnabled() ? "停止监听" : "开启吸附弹窗", true);
        if (hint.getText().length() == 0) {
            hint.setText("开启后，把笔吸到机身顶边会从屏幕顶部滑出电量提示。");
        }
    }
}
