package com.eta.advsettings;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 运行状态：把 App 依赖的授权与底层条件逐条列出来。
 * 修不好的项给出可执行的跳转（root 授权、悬浮窗、通知、电池优化、模块）。
 */
public class StatusActivity extends Activity {

    private static final String MODULE_DIR = "/data/adb/modules/eta_advsettings";
    private static final String KSU_MANAGER = "com.resukisu.resukisu";
    private static final int UNKNOWN = 0, OK = 1, BAD = 2;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private LinearLayout root;
    private TextView summaryBig;
    private TextView summarySub;
    private boolean checking = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);
        root = p.root;
        Ui.header(this, p, "高级设置", "运行状态",
                "根授权、悬浮窗、通知、KSU 模块、笔节点与补丁进程");

        LinearLayout panel = Ui.ivoryPanel(this);
        TextView label = Ui.label(this, "Status");
        label.setTextColor(Deco.ANTIQUE);
        panel.addView(label);

        summaryBig = Ui.strong(this, "检测中", 40, Deco.MIDNIGHT);
        summaryBig.setGravity(Gravity.CENTER);
        summaryBig.setPadding(0, Ui.dp(this, 10), 0, 0);
        panel.addView(summaryBig);

        summarySub = Ui.body(this, "", 12, 0x991A1A2E);
        summarySub.setGravity(Gravity.CENTER);
        summarySub.setPadding(0, Ui.dp(this, 8), 0, 0);
        panel.addView(summarySub);

        LinearLayout.LayoutParams plp = Ui.panelLp(this, 640);
        plp.bottomMargin = Ui.dp(this, 18);
        p.root.addView(panel, plp);

        addCheck("ROOT", "App 的 su 授权；换签名或重装后会失效");
        addCheck("MODULE", "KSU 模块 eta_advsettings 已安装并启用");
        addCheck("OVERLAY", "悬浮窗权限，电量弹窗需要");
        addCheck("NOTIFY", "通知权限，前台服务需要");
        addCheck("BATTERY", "电池优化白名单，避免服务被休眠");
        addCheck("PENCIL", "手写笔电量节点可读");
        addCheck("DAEMON", "补丁版 gk3pend 正在运行");

        TextView again = Ui.cta(this, "重新检测");
        Ui.click(again, new Runnable() {
            @Override public void run() { runChecks(); }
        });
        LinearLayout.LayoutParams alp = Ui.actionLp(this);
        alp.topMargin = Ui.dp(this, 22);
        p.root.addView(again, alp);

        Ui.footer(this, p, "Art Deco · Diagnostics");
        setContentView(p.scroll);
        runChecks();
    }

    @Override protected void onResume() {
        super.onResume();
        // 从系统设置授权回来时自动复检
        if (summaryBig != null && !"检测中".equals(summaryBig.getText().toString())) {
            runChecks();
        }
    }

    // ── 单项 ─────────────────────────────────────────────────────────
    private final class Item {
        final String title;
        final String desc;
        TextView status;
        Runnable fix;

        Item(String title, String desc) {
            this.title = title;
            this.desc = desc;
        }

        void set(int state, String text, String fixHint) {
            status.setText(text);
            status.setTextColor(state == OK ? Deco.GOLD
                    : state == BAD ? Deco.DANGER : Deco.IVORY_45);
        }
    }

    private void addCheck(final String label, String desc) {
        final Item it = new Item(label, desc);

        LinearLayout card = Ui.tile(this);
        card.addView(Ui.label(this, label));

        TextView d = Ui.body(this, desc, 12, Deco.IVORY_45);
        d.setGravity(Gravity.CENTER);
        d.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(d);

        TextView s = Ui.strong(this, "检测中…", 15, Deco.IVORY_45);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(s);
        it.status = s;

        card.setLayoutParams(Ui.spaced(this, 10));
        Ui.click(card, new Runnable() {
            @Override public void run() {
                if (it.fix != null) it.fix.run();
            }
        });
        root.addView(card);
        items.add(it);
    }

    // ── 检测 ─────────────────────────────────────────────────────────
    private void runChecks() {
        if (checking) return;
        checking = true;
        summaryBig.setText("检测中");
        summarySub.setText("");
        for (Item it : items) {
            it.status.setText("检测中…");
            it.status.setTextColor(Deco.IVORY_45);
            it.fix = null;
        }

        new Thread(new Runnable() {
            @Override public void run() {
                final Root.Result su = Root.execSync("id -u", 12000);
                final boolean rooted = su.ok() && "0".equals(su.trim());

                final String module = rooted ? Root.execSync(
                        "M=" + MODULE_DIR + "; "
                        + "if [ ! -f $M/module.prop ]; then echo missing; "
                        + "elif [ -e $M/disabled ] || [ -e $M/remove ]; then echo disabled; "
                        + "else echo ok; fi", 12000).trim() : "";

                final String daemon = rooted ? Root.execSync(
                        "GK=" + MODULE_DIR + "/bin/gk3pend; "
                        + "for d in /proc/[0-9]*/cmdline; do "
                        + "[ \"$(tr '\\0' '\\n' < $d 2>/dev/null | head -1)\" = \"$GK\" ] && echo up; done",
                        12000).trim() : "";

                final int cap = PencilService.readIntDirect(
                        PencilService.SYS_DIR + "capacity");

                final boolean overlay = Settings.canDrawOverlays(StatusActivity.this);
                final boolean notify = Build.VERSION.SDK_INT < 33
                        || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                        == PackageManager.PERMISSION_GRANTED;
                final boolean battery = checkBattery();

                main.post(new Runnable() {
                    @Override public void run() {
                        apply(rooted, module, daemon, cap, overlay, notify, battery);
                        checking = false;
                    }
                });
            }
        }, "eta-status").start();
    }

    private boolean checkBattery() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private void apply(boolean rooted, String module, String daemon, int cap,
                       boolean overlay, boolean notify, boolean battery) {
        int bad = 0;

        // ROOT
        Item rootItem = items.get(0);
        if (rooted) {
            rootItem.set(OK, "已授权", null);
        } else {
            bad++;
            rootItem.set(BAD, "未授权 · 点这里打开内核管理器", null);
            rootItem.fix = new Runnable() {
                @Override public void run() { openKsuManager(); }
            };
        }

        // MODULE
        Item mod = items.get(1);
        if (!rooted) {
            bad++;
            mod.set(BAD, "无法检测（需要 root 授权）", null);
        } else if ("ok".equals(module)) {
            mod.set(OK, "已安装并启用", null);
        } else {
            bad++;
            mod.set(BAD, "missing".equals(module) ? "未安装 · 点这里安装" : "已安装但被禁用",
                    null);
            mod.fix = new Runnable() {
                @Override public void run() {
                    startActivity(new Intent(StatusActivity.this, ModuleActivity.class));
                }
            };
        }

        // OVERLAY
        Item ov = items.get(2);
        if (overlay) {
            ov.set(OK, "已授予", null);
        } else {
            bad++;
            ov.set(BAD, "未授予 · 点这里去授权", null);
            ov.fix = new Runnable() {
                @Override public void run() {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Throwable ignored) {
                    }
                }
            };
        }

        // NOTIFY
        Item nt = items.get(3);
        if (notify) {
            nt.set(OK, "已授予", null);
        } else {
            bad++;
            nt.set(BAD, "未授予 · 点这里申请", null);
            nt.fix = new Runnable() {
                @Override public void run() {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                }
            };
        }

        // BATTERY
        Item bt = items.get(4);
        if (battery) {
            bt.set(OK, "已加入白名单", null);
        } else {
            bad++;
            bt.set(BAD, "未加入 · 点这里加入", null);
            bt.fix = new Runnable() {
                @Override public void run() {
                    Root.exec("dumpsys deviceidle whitelist +" + getPackageName(),
                            15000, new Root.Cb() {
                                @Override public void onResult(Root.Result r) {
                                    runChecks();
                                }
                            });
                }
            };
        }

        // PENCIL
        Item pn = items.get(5);
        if (cap >= 0) {
            pn.set(OK, "可读 · 当前 " + cap + "%", null);
        } else {
            bad++;
            pn.set(BAD, "读不到节点（笔未吸附或模块未生效）", null);
            pn.fix = new Runnable() {
                @Override public void run() { runChecks(); }
            };
        }

        // DAEMON
        Item dm = items.get(6);
        if (!rooted) {
            bad++;
            dm.set(BAD, "无法检测（需要 root 授权）", null);
        } else if (daemon.contains("up")) {
            dm.set(OK, "正在运行", null);
        } else {
            bad++;
            dm.set(BAD, "未运行（等看护拉起或重启一次）", null);
            dm.fix = new Runnable() {
                @Override public void run() { runChecks(); }
            };
        }

        int okCount = items.size() - bad;
        summaryBig.setText(okCount + " / " + items.size());
        if (bad == 0) {
            summaryBig.setTextColor(Deco.MIDNIGHT);
            summarySub.setText("全部就绪，功能可以正常使用。");
        } else {
            summaryBig.setTextColor(0xFF8A3A2E);
            summarySub.setText("有 " + bad + " 项需要处理，点下面的条目按提示操作。");
        }
    }

    private void openKsuManager() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(KSU_MANAGER);
            if (i == null) {
                i = new Intent();
                i.setClassName(KSU_MANAGER, KSU_MANAGER + ".ui.MainActivity");
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            summarySub.setText("没找到内核管理器（" + KSU_MANAGER + "），请手动打开。");
        }
    }
}
