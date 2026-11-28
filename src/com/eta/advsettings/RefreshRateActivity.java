package com.eta.advsettings;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 刷新率详情页：整屏在两个物理显示模式之间切换。
 *
 * 本机 DRM 只注册了 1600x2560@120（mode group 1）和 1600x2560@60（group 2）两档，
 * 没有 VRR，所以这里只做二选一，不编造 90/48 之类的档位。
 *
 * 实测结论（2026-11-28）：
 *  - DisplayModeDirector 的 min_refresh_rate 是硬下限，会直接否决低模式：min=119.99989 时
 *    即使 set-user-preferred-display-mode 指定 60 也不生效；peak_refresh_rate 是硬上限，但
 *    在 min 更高的冲突场景下 min 优先。因此切 60 必须把 min 和 peak 一起压到 60。
 *  - 切回 120 要还原用户原本的 min（本机为 119.99989）并删掉 peak。
 */
public class RefreshRateActivity extends Activity {

    private static final String PREFS = "refresh_rate";
    private static final String K_MIN = "backup_min";
    private static final String K_PEAK = "backup_peak";
    /** crDroid 默认的“强制高刷”下限值；拿不到备份时用它兜底。 */
    private static final String DEFAULT_MIN = "119.99989";

    private TextView statusLine;
    private TextView statusSub;
    private TextView note;
    private LinearLayout list;

    private boolean rooted = false;
    private boolean busy = false;
    private String loadError = null;

    private int activeModeId = 0;
    private String minVal = null;
    private String peakVal = null;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);
        Ui.header(this, p, "高级设置", "刷新率", "整屏 60 / 120 Hz 两档物理模式");
        LinearLayout root = p.root;

        LinearLayout card = Ui.card(this);
        card.addView(Ui.label(this, "Current Mode"));

        statusLine = Ui.strong(this, "读取中…", 24, Deco.IVORY);
        statusLine.setGravity(Gravity.CENTER);
        statusLine.setLetterSpacing(0.08f);
        statusLine.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(statusLine);

        statusSub = Ui.body(this, "", 12, Deco.IVORY_45);
        statusSub.setGravity(Gravity.CENTER);
        statusSub.setPadding(0, Ui.dp(this, 10), 0, 0);
        card.addView(statusSub);

        card.setLayoutParams(Ui.spaced(this, 16));
        root.addView(card);

        note = Ui.body(this, "", 13, Deco.IVORY_45);
        note.setGravity(Gravity.CENTER);
        note.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 4));
        root.addView(note);

        Ui.sectionLabel(this, root, "刷新率档位");

        list = Ui.column(this);
        root.addView(list);

        TextView foot = Ui.text(this,
                "两档都是面板的物理模式，切换时屏幕会短暂重配（触控和手写笔会瞬间中断），"
                        + "不是无缝切换。值写在系统设置里，重启后保持；"
                        + "选 60 Hz 才能真的降低扫描与 DSI 带宽。",
                11, Deco.IVORY_28);
        foot.setGravity(Gravity.CENTER);
        foot.setLineSpacing(Ui.dp(this, 4), 1f);
        foot.setPadding(Ui.dp(this, 10), Ui.dp(this, 26), Ui.dp(this, 10), 0);
        root.addView(foot);

        Ui.footer(this, p, "Art Deco · Display");
        setContentView(p.scroll);

        Root.probe(new Root.Cb() {
            @Override public void onResult(Root.Result r) {
                rooted = "0".equals(r.trim());
                if (rooted) {
                    loadState();
                } else {
                    loadError = "没有 root 权限，无法切换刷新率";
                    rebuild();
                }
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (rooted && !busy) loadState();
    }

    private void loadState() {
        loadState(0);
    }

    /**
     * 切换后 DisplayManager 要过 1~3 秒才真正换 mode，这时 settings 已经是新值、
     * dumpsys 还报旧 modeId。不一致就隔 700ms 再读，最多 4 次，避免界面停在中途状态。
     */
    private void loadState(final int attempt) {
        Root.exec("settings get system min_refresh_rate; "
                        + "settings get system peak_refresh_rate; "
                        + "dumpsys display 2>/dev/null | grep -m1 mActiveModeId",
                20000, new Root.Cb() {
                    @Override public void onResult(Root.Result r) {
                        parse(r.out);
                        if (attempt < 3 && mismatch()) {
                            list.postDelayed(new Runnable() {
                                @Override public void run() { loadState(attempt + 1); }
                            }, 700);
                            return;
                        }
                        rebuild();
                    }
                });
    }

    /** 设置里的期望值（min<=60 且 peak<=60 才是 60 Hz）和当前 modeId 不符时返回 true。 */
    private boolean mismatch() {
        if (activeModeId <= 0) return false;
        float mn = f(minVal), pk = f(peakVal);
        boolean want60 = mn > 0 && mn <= 60.5f && pk > 0 && pk <= 60.5f;
        return (activeModeId == 2) != want60;
    }

    private static float f(String v) {
        if (v == null || v.equals("null") || v.isEmpty()) return -1f;
        try {
            return Float.parseFloat(v);
        } catch (Throwable t) {
            return -1f;
        }
    }

    private void parse(String out) {
        minVal = null;
        peakVal = null;
        activeModeId = 0;
        // 输出固定为三行：min_refresh_rate 的值、peak_refresh_rate 的值、mActiveModeId=…
        int idx = 0;
        for (String raw : out.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            int i = line.indexOf("mActiveModeId=");
            if (i >= 0) {
                activeModeId = num(line.substring(i + "mActiveModeId=".length()));
            } else if (idx == 0) {
                minVal = line;
                idx = 1;
            } else if (idx == 1) {
                peakVal = line;
                idx = 2;
            }
        }
        if (activeModeId <= 0) loadError = "读不到当前显示模式，检查 root 是否可用";
    }

    private static int num(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
            else break;
        }
        try {
            return sb.length() == 0 ? 0 : Integer.parseInt(sb.toString());
        } catch (Throwable t) {
            return 0;
        }
    }

    private boolean at60() {
        return activeModeId == 2;
    }

    private void rebuild() {
        list.removeAllViews();

        if (activeModeId > 0) {
            boolean hz60 = at60();
            Ui.put(statusLine, hz60 ? "60 Hz" : "120 Hz", true);
            Ui.put(statusSub, "modeId " + activeModeId
                    + "  ·  min " + val(minVal) + "  ·  peak " + val(peakVal), false);
        } else {
            Ui.put(statusLine, "—", true);
            Ui.put(statusSub, "无法读取当前状态", false);
        }

        StringBuilder sb = new StringBuilder();
        if (!rooted) {
            sb.append("未获得 root 授权，无法切换刷新率。");
        } else if (loadError != null) {
            sb.append(loadError);
        } else if (at60()) {
            sb.append("当前 60 Hz，扫描频率与 DSI 带宽减半，滚动会更顿。");
        } else {
            sb.append("当前 120 Hz，最流畅的一档。");
        }
        Ui.put(note, sb.toString(), false);

        boolean enabled = rooted && !busy && activeModeId > 0;

        list.addView(row("120 Hz", "原生高刷 · 最流畅", !at60(), enabled, new Runnable() {
            @Override public void run() { apply(false); }
        }));
        list.addView(row("60 Hz", "扫描减半 · 省电", at60(), enabled, new Runnable() {
            @Override public void run() { apply(true); }
        }));
    }

    private String val(String v) {
        if (v == null || v.equals("null") || v.isEmpty()) return "—";
        return v;
    }

    private void apply(boolean to60) {
        if (busy || !rooted || activeModeId <= 0) return;
        if (to60 == at60()) return;
        busy = true;
        Ui.put(note, "正在切换…", false);

        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        String cmd;
        if (to60) {
            // 记住用户原来的值，回 120 时原样还原
            sp.edit().putString(K_MIN, minVal).putString(K_PEAK, peakVal).apply();
            cmd = "settings put system min_refresh_rate 60; "
                    + "settings put system peak_refresh_rate 60";
        } else {
            String m = sp.getString(K_MIN, null);
            if (m == null || m.isEmpty() || m.equals("null")) m = DEFAULT_MIN;
            cmd = "settings put system min_refresh_rate " + m;
            String pk = sp.getString(K_PEAK, null);
            if (pk == null || pk.isEmpty() || pk.equals("null")) {
                cmd += "; settings delete system peak_refresh_rate";
            } else {
                cmd += "; settings put system peak_refresh_rate " + pk;
            }
        }

        Root.exec(cmd, 25000, new Root.Cb() {
            @Override public void onResult(Root.Result r) {
                busy = false;
                if (!r.ok()) loadError = "切换失败：" + r.trim();
                else loadError = null;
                loadState();
            }
        });
    }

    /** 档位行：居中，选中态用金线 + 金底。 */
    private View row(String title, String desc, boolean active, boolean enabled, final Runnable action) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(Ui.plate(this, 0x00000000,
                active ? Deco.GOLD : Deco.ANTIQUE_40, active ? 2f : 1f));
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));

        TextView t = Ui.strong(this, title, 18, active ? Deco.GOLD : Deco.IVORY);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.1f);
        box.addView(t);

        TextView d = Ui.body(this, desc, 11, Deco.IVORY_45);
        d.setTypeface(Deco.serif(false));
        d.setGravity(Gravity.CENTER);
        d.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(d);

        if (active) {
            TextView mark = Ui.label(this, "Current");
            mark.setPadding(0, Ui.dp(this, 10), 0, 0);
            box.addView(mark);
        }

        if (enabled && !active) {
            Ui.click(box, action);
        } else if (!enabled) {
            box.setAlpha(0.4f);
        }
        box.setLayoutParams(Ui.spaced(this, 8));
        return box;
    }
}
