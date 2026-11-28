package com.eta.advsettings;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 首页：装饰艺术风格的菜单画卷。 */
public class MainActivity extends Activity {

    private final List<Card> cards = new ArrayList<>();
    private boolean moduleReady = false;


    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Ui.Page p = Ui.page(this);

        TextView brand = Ui.label(this, "Advanced Settings");
        brand.setLetterSpacing(0.3f);
        p.root.addView(brand);

        TextView title = Ui.strong(this, "高级设置", 40, Deco.IVORY);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.2f);
        title.setPadding(0, Ui.dp(this, 14), 0, 0);
        p.root.addView(title);

        TextView cap = Ui.body(this, "本机功能开关", 14, Deco.IVORY_45);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, Ui.dp(this, 10), 0, 0);
        p.root.addView(cap);

        p.root.addView(Ui.divider(this));

        // 自适应网格：列数由可用宽度决定，以后加功能只需再 addCard
        Ui.CardGrid grid = Ui.cardGrid(this, p.contentWidthDp);
        p.root.addView(grid);

        addCard(grid, "状态", "根授权、悬浮窗与模块的就绪情况", StatusActivity.class, false);
        addCard(grid, "触控笔", "电量弹窗与摘下提醒",
                PenSettingsActivity.class, true);
        addCard(grid, "分辨率", "等比缩放渲染分辨率",
                ResolutionActivity.class, true);
        addCard(grid, "刷新率", "整屏 60 / 120 Hz 切换",
                RefreshRateActivity.class, false);
        addCard(grid, "模块", "安装与更新底层模块",
                ModuleActivity.class, false);

        p.root.addView(Ui.divider(this));
        Ui.footer(this, p, "MMXXVI · SZTM");

        setContentView(p.scroll);

        // 两个功能都由 KSU 模块提供（sepolicy + 补丁版 gk3pend + resoadapt CLI），
        // 模块没装或没启用时一级菜单直接置灰，别让人点进去看空数据。
        refreshCards(false);   // 先按"不可用"画，检测完成再恢复
        detectModule();
    }

    @Override protected void onResume() {
        super.onResume();
        // 从 KernelSU 装完模块回来时能自己亮起来
        detectModule();
    }

    private void detectModule() {
        Root.exec("M=/data/adb/modules/eta_advsettings; "
                + "if [ ! -f $M/module.prop ]; then echo missing; "
                + "elif [ -f $M/disabled ] || [ -f $M/remove ]; then echo disabled; "
                + "else echo ok; fi", 15000, new Root.Cb() {
            @Override public void onResult(Root.Result r) {
                refreshCards("ok".equals(r.trim()));
            }
        });
    }

    private void refreshCards(boolean ready) {
        moduleReady = ready;
        for (Card c : cards) {
            if (!c.requiresModule) continue;   // 「模块」卡片本身就是用来装模块的，永远可点
            if (ready) {
                c.view.setBackground(Ui.plate(this, Deco.SLATE, Deco.ANTIQUE_60));
                c.title.setTextColor(Deco.IVORY);
                c.sub.setTextColor(Deco.IVORY_45);
                c.mark.setBackgroundColor(Deco.GOLD);
            } else {
                c.view.setBackground(Ui.plate(this, 0xFF23233A, Deco.ANTIQUE_40));
                c.title.setTextColor(Deco.IVORY_45);
                c.sub.setTextColor(Deco.IVORY_28);
                c.mark.setBackgroundColor(Deco.ANTIQUE_40);
            }
        }
    }

    private void addCard(Ui.CardGrid grid, String name, String desc,
                         final Class<?> target, final boolean requiresModule) {
        Card c = new Card();
        c.target = target;
        c.requiresModule = requiresModule;

        LinearLayout box = Ui.card(this);
        box.addView(Deco.fan(this), Ui.centered(this));

        TextView title = Ui.strong(this, name, 24, Deco.IVORY);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.12f);
        title.setPadding(0, Ui.dp(this, 18), 0, 0);
        box.addView(title);

        TextView sub = Ui.body(this, desc, 13, Deco.IVORY_45);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(sub);

        View mark = new View(this);
        mark.setBackgroundColor(Deco.GOLD);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Math.max(1, Ui.dp(this, 1)));
        mlp.topMargin = Ui.dp(this, 22);
        box.addView(mark, mlp);

        grid.addCard(box);
        Ui.click(box, new Runnable() {
            @Override public void run() {
                if (!requiresModule || moduleReady) {
                    startActivity(new Intent(MainActivity.this, target));
                } else {
                    Toast.makeText(MainActivity.this,
                            "缺少 root 授权或 KSU 模块，点「状态」看具体原因",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });

        c.view = box;
        c.title = title;
        c.sub = sub;
        c.mark = mark;
        cards.add(c);
    }

    private View ruleLine(int color) {
        View v = Ui.rule(this, color);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.topMargin = Ui.dp(this, 8);
        return v;
    }

    private static final class Card {
        LinearLayout view;
        TextView title;
        TextView sub;
        View mark;
        Class<?> target;
        boolean requiresModule;
    }
}
