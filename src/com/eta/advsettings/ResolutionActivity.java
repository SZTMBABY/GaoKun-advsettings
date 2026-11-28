package com.eta.advsettings;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 分辨率详情页：读 resoadapt CLI 的 profile，等比缩放渲染分辨率。 */
public class ResolutionActivity extends Activity {

    private static final String CLI = "/data/adb/resoadapt/bin/resoadapt.sh";
    private static final int[] STEPS = {95, 90, 85, 80, 75, 70};

    private TextView statusLine;
    private TextView statusSub;
    private TextView note;
    private LinearLayout list;

    private boolean rooted = false;
    private boolean busy = false;
    private String profile = null;
    private String loadError = null;

    private int physW = 0, physH = 0, physD = 0;
    private int ovW = 0, ovH = 0, ovD = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);
        Ui.header(this, p, "高级设置", "分辨率", "等比缩放渲染分辨率，省电、降热、提帧");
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

        Ui.sectionLabel(this, root, "渲染档位");

        list = Ui.column(this);
        root.addView(list);

        TextView foot = Ui.text(this,
                "缩放时像素与密度同比变化，所以布局、字号、图标的物理大小都不变，只是清晰度下降。"
                        + "最低 70%。切换会立即生效，重启后由模块恢复上次档位。",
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
                    loadError = "没有 root 权限，无法读取或切换分辨率";
                    rebuild();
                }
            }
        });
    }

    private void loadState() {
        Root.exec("cat /data/adb/resoadapt/state 2>/dev/null; echo ===; wm size; wm density",
                15000, new Root.Cb() {
                    @Override public void onResult(Root.Result r) {
                        parse(r.out);
                        rebuild();
                    }
                });
    }

    private void parse(String out) {
        profile = null;
        physW = physH = physD = ovW = ovH = ovD = 0;
        String[] lines = out.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.equals("===")) continue;
            if (line.startsWith("Physical size:")) {
                int[] wh = dims(line);
                physW = wh[0];
                physH = wh[1];
            } else if (line.startsWith("Override size:")) {
                int[] wh = dims(line);
                ovW = wh[0];
                ovH = wh[1];
            } else if (line.startsWith("Physical density:")) {
                physD = num(line);
            } else if (line.startsWith("Override density:")) {
                ovD = num(line);
            } else if (!line.contains(":") && !line.contains(" ")) {
                profile = line;
            }
        }
        if (physW <= 0) loadError = "读不到物理分辨率，检查 root 或模块是否就绪";
    }

    private static int[] dims(String line) {
        int i = line.lastIndexOf(':');
        if (i < 0) return new int[]{0, 0};
        String v = line.substring(i + 1).trim();
        int x = v.indexOf('x');
        if (x < 0) return new int[]{0, 0};
        try {
            return new int[]{Integer.parseInt(v.substring(0, x).trim()),
                    Integer.parseInt(v.substring(x + 1).trim())};
        } catch (Throwable t) {
            return new int[]{0, 0};
        }
    }

    private static int num(String line) {
        int i = line.lastIndexOf(':');
        if (i < 0) return 0;
        try {
            return Integer.parseInt(line.substring(i + 1).trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private void rebuild() {
        list.removeAllViews();

        int cw = ovW > 0 ? ovW : physW;
        int ch = ovH > 0 ? ovH : physH;
        int cd = ovD > 0 ? ovD : physD;

        if (physW > 0 && cw > 0) {
            boolean native_ = ovW <= 0;
            Ui.put(statusLine, native_ ? "原生分辨率" : pctLabel(cw, physW), true);
            Ui.put(statusSub, cw + "×" + ch + " px @" + cd + "dpi"
                    + "  ·  " + (cw * 160 / Math.max(1, cd)) + "×" + (ch * 160 / Math.max(1, cd)) + " dp"
                    + (native_ ? "  ·  未启用缩放" : ""), false);
        } else {
            Ui.put(statusLine, "—", true);
            Ui.put(statusSub, "无法读取当前状态", false);
        }

        StringBuilder sb = new StringBuilder();
        if (!rooted) {
            sb.append("未获得 root 授权，无法切换分辨率。");
        } else if (loadError != null) {
            sb.append(loadError);
        } else if (ovW <= 0) {
            sb.append("当前为原生分辨率。");
        } else if (profile == null) {
            sb.append("已启用自定义分辨率（不是通过档位设置）。");
        } else {
            sb.append("当前档位 · ").append(prettyName(profile));
        }
        Ui.put(note, sb.toString(), false);

        boolean enabled = rooted && !busy;

        list.addView(row("原生 100%",
                physW > 0 ? physW + "×" + physH + " @" + physD + "dpi" : "1600×2560 @240dpi",
                ovW <= 0, enabled, new Runnable() {
                    @Override public void run() { applyProfile(null); }
                }));

        for (final int step : STEPS) {
            int[] calc = scale(step);
            String title = "缩放 " + step + "%";
            String desc = calc[0] + "×" + calc[1] + " @" + calc[2] + "dpi";
            boolean active = ("scale" + step).equals(profile)
                    || (profile == null && ovW > 0 && calc[0] == ovW && calc[2] == ovD);
            list.addView(row(title, desc, active, enabled, new Runnable() {
                @Override public void run() { applyProfile(step); }
            }));
        }
    }

    private String prettyName(String p) {
        if (p == null) return "未知";
        if ("native".equals(p)) return "原生 100%";
        if (p.startsWith("scale")) {
            String n = p.substring(5);
            if (n.matches("\\d+")) return "缩放 " + n + "%";
        }
        return p;
    }

    private String pctLabel(int w, int pw) {
        int pct = Math.round(w * 100f / pw);
        return "缩放 " + pct + "%";
    }

    /** 与 resoadapt.sh 的 calc_scale 同算法：先定密度，再按密度反算像素。 */
    private int[] scale(int pct) {
        int pw = physW > 0 ? physW : 1600;
        int ph = physH > 0 ? physH : 2560;
        int pd = physD > 0 ? physD : 240;
        int sd = (pd * pct + 50) / 100;
        if (sd < 72) sd = 72;
        int sw = (pw * sd + pd / 2) / pd;
        int sh = (ph * sd + pd / 2) / pd;
        return new int[]{sw, sh, sd};
    }

    /** 档位行：严格居中，选中态用金线 + 金底。 */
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

        if (enabled) {
            Ui.click(box, action);
        } else {
            box.setAlpha(0.4f);
        }
        box.setLayoutParams(Ui.spaced(this, 8));
        return box;
    }

    private void applyProfile(Integer step) {
        if (busy || !rooted) return;
        busy = true;
        Ui.put(note, "正在切换…", false);
        String cmd = step == null
                ? "sh " + CLI + " reset"
                : "sh " + CLI + " scale " + step;
        Root.exec(cmd, 25000, new Root.Cb() {
            @Override public void onResult(Root.Result r) {
                busy = false;
                if (!r.ok()) {
                    loadError = "切换失败：" + r.trim();
                } else {
                    loadError = null;
                }
                setTitle(getTitle());
                loadState();
            }
        });
    }
}
