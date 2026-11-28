package com.eta.advsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 模块页：显示已装模块版本与 App 内置的模块包版本，一键交给 ksud 安装。
 * 模块 zip 打在 assets 里（eta_advsettings.zip），装完由 KSU 在下次开机合入
 * /data/adb/modules，所以装完要重启才生效。
 */
public class ModuleActivity extends Activity {

    private static final String ZIP_NAME = "eta_advsettings.zip";
    private static final String MODULE_DIR = "/data/adb/modules/eta_advsettings";
    private static final String KSUD = "/data/adb/ksud";

    private TextView installedLine;
    private TextView bundledLine;
    private TextView resultLine;
    private TextView actionBtn;

    private String curVer = null, curVc = null;
    private String newVer = null, newVc = null;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);
        Ui.header(this, p, "高级设置", "KSU 模块", "手写笔电量与分辨率适配的底层支撑");

        installedLine = Ui.strong(this, "读取中…", 18, Deco.IVORY);
        bundledLine = Ui.strong(this, "读取中…", 18, Deco.IVORY);
        resultLine = Ui.body(this, "", 12, Deco.IVORY_45);

        p.root.addView(infoBox("已安装", installedLine));
        p.root.addView(infoBox("App 内置", bundledLine));

        actionBtn = Ui.cta(this, "安装模块");
        LinearLayout.LayoutParams lp = Ui.actionLp(this);
        lp.topMargin = Ui.dp(this, 20);
        Ui.click(actionBtn, new Runnable() {
            @Override public void run() { confirmInstall(); }
        });
        p.root.addView(actionBtn, lp);

        resultLine.setGravity(Gravity.CENTER);
        resultLine.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8), 0);
        p.root.addView(resultLine);

        TextView tip = Ui.body(this,
                "安装后模块会在下次开机合入 /data/adb/modules，重启才生效。",
                12, Deco.IVORY_45);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10), 0);
        p.root.addView(tip);

        Ui.footer(this, p, "Art Deco · Module");
        setContentView(p.scroll);
        refresh();
    }

    private View infoBox(String label, TextView value) {
        LinearLayout box = Ui.card(this);
        box.addView(Ui.label(this, label));
        value.setGravity(Gravity.CENTER);
        value.setLetterSpacing(0.06f);
        value.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(value);
        box.setLayoutParams(Ui.spaced(this, 12));
        return box;
    }

    private void refresh() {
        new Thread(new Runnable() {
            @Override public void run() {
                final Root.Result cur = Root.execSync(
                        "if [ -f " + MODULE_DIR + "/module.prop ]; then "
                        + "cat " + MODULE_DIR + "/module.prop; "
                        + "elif [ -f " + MODULE_DIR + "/remove ] || [ -f " + MODULE_DIR + "/disabled ]; then "
                        + "echo STATE_DISABLED; "
                        + "else echo STATE_MISSING; fi", 20000);
                String zip = readBundledProp();
                final String zp = zip;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        applyCur(cur);
                        applyBundled(zp);
                    }
                });
            }
        }).start();
    }

    private void applyCur(Root.Result r) {
        String out = r.trim();
        if (out.contains("STATE_MISSING")) {
            curVer = null; curVc = null;
            Ui.put(installedLine, "未安装", true);
            installedLine.setTextColor(Deco.IVORY_45);
        } else if (out.contains("STATE_DISABLED")) {
            curVer = null; curVc = null;
            Ui.put(installedLine, "已安装但被禁用", true);
            installedLine.setTextColor(Deco.DANGER);
        } else {
            curVer = prop(out, "version");
            curVc = prop(out, "versionCode");
            Ui.put(installedLine, "v" + curVer + "（vc" + curVc + "）", true);
            installedLine.setTextColor(Deco.IVORY);
        }
        updateAction();
    }

    private void applyBundled(String prop) {
        newVer = prop(prop, "version");
        newVc = prop(prop, "versionCode");
        Ui.put(bundledLine, "v" + newVer + "（vc" + newVc + "）", true);
        bundledLine.setTextColor(Deco.IVORY);
        updateAction();
    }

    private void updateAction() {
        if (newVc == null) return;
        if (curVc == null) {
            Ui.put(actionBtn, "安装模块", true);
        } else if (toInt(curVc) < toInt(newVc)) {
            Ui.put(actionBtn, "更新到 v" + newVer, true);
        } else {
            Ui.put(actionBtn, "重新安装 v" + newVer, true);
        }
    }

    private void confirmInstall() {
        String msg;
        if (curVc == null) {
            msg = "将把内置模块 v" + newVer + " 安装到 KernelSU，重启后生效。";
        } else if (toInt(curVc) < toInt(newVc)) {
            msg = "当前 v" + curVer + " → v" + newVer + "，安装后重启生效。";
        } else {
            msg = "重新安装 v" + newVer + "（覆盖当前版本），重启后生效。";
        }
        new AlertDialog.Builder(this)
                .setTitle("安装模块")
                .setMessage(msg)
                .setNegativeButton("取消", null)
                .setPositiveButton("安装", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { doInstall(); }
                })
                .show();
    }

    private void doInstall() {
        actionBtn.setEnabled(false);
        actionBtn.setAlpha(0.6f);
        resultLine.setTextColor(Deco.IVORY_45);
        Ui.put(resultLine, "正在解压…", false);
        new Thread(new Runnable() {
            @Override public void run() {
                File zip = new File(getCacheDir(), ZIP_NAME);
                String err = null;
                try {
                    copyAsset(zip);
                } catch (Throwable t) {
                    err = "解压失败: " + t;
                }
                final Root.Result r = err == null
                        ? Root.execSync(KSUD + " module install " + zip.getAbsolutePath() + " 2>&1", 180000)
                        : null;
                final String e = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        actionBtn.setEnabled(true);
                        actionBtn.setAlpha(1f);
                        if (e != null) {
                            resultLine.setTextColor(Deco.DANGER);
                            Ui.put(resultLine, e, false);
                            return;
                        }
                        String out = r == null ? "" : r.trim();
                        if (r != null && out.toLowerCase().contains("success")) {
                            resultLine.setTextColor(Deco.GOLD);
                            Ui.put(resultLine, "安装成功，重启后生效。", false);
                            refresh();
                            askReboot();
                        } else {
                            resultLine.setTextColor(Deco.DANGER);
                            Ui.put(resultLine, "安装失败：" + (out.isEmpty() ? "退出码 " + (r == null ? -1 : r.code) : out), false);
                        }
                    }
                });
            }
        }).start();
    }

    private void askReboot() {
        new AlertDialog.Builder(this)
                .setTitle("安装完成")
                .setMessage("模块已交给 KernelSU，重启后合入并生效。现在重启吗？")
                .setNegativeButton("稍后", null)
                .setPositiveButton("立即重启", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { reboot(); }
                })
                .show();
    }

    private void reboot() {
        Ui.put(resultLine, "正在重启…", false);
        Root.exec("svc power reboot", 15000, null);
    }

    private void copyAsset(File dst) throws Exception {
        InputStream in = getAssets().open(ZIP_NAME);
        OutputStream out = new FileOutputStream(dst);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { out.close(); } catch (Throwable ignored) {}
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    /** 直接从内嵌 zip 里取 module.prop，用来显示"App 内置"版本。 */
    private String readBundledProp() {
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(getAssets().open(ZIP_NAME));
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (!"module.prop".equals(e.getName())) continue;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[1024];
                int n;
                while ((n = zis.read(buf)) > 0) b.write(buf, 0, n);
                return new String(b.toByteArray(), "UTF-8");
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (zis != null) zis.close(); } catch (Throwable ignored) {}
        }
        return "";
    }

    private static String prop(String propText, String key) {
        if (propText == null) return null;
        for (String line : propText.split("\n")) {
            int i = line.indexOf('=');
            if (i <= 0) continue;
            if (line.substring(0, i).trim().equals(key)) return line.substring(i + 1).trim();
        }
        return null;
    }

    private static int toInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; }
    }
}
