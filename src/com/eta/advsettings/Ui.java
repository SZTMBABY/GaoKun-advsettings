package com.eta.advsettings;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

/** 装饰艺术风格 UI 工具：纯 framework 实现，不依赖 androidx。 */
final class Ui {
    private Ui() {}

    // ── 单位 ───────────────────────────────────────────────
    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static float fd(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    // ── 字体：中文走系统宋体，拉丁走 Cinzel ────────────────
    static boolean cjk(CharSequence s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x2E80) return true;
        }
        return false;
    }

    static Typeface font(Context c, CharSequence s, boolean bold) {
        return cjk(s) ? Deco.serif(bold) : Deco.cinzel(c, bold);
    }

    /** Material 3 窗口尺寸类别：0 compact <600、1 medium <840、2 expanded <1200、3 large <1600、4 xlarge。 */
    static int windowClass(Context c) {
        int w = c.getResources().getConfiguration().screenWidthDp;
        if (w >= 1600) return 4;
        if (w >= 1200) return 3;
        if (w >= 840) return 2;
        if (w >= 600) return 1;
        return 0;
    }

    /** 页边距随窗口类别递增（16/24/24/32/32dp）。 */
    static int pageMargin(Context c) {
        switch (windowClass(c)) {
            case 0: return 16;
            case 1: return 24;
            case 2: return 24;
            case 3: return 32;
            default: return 32;
        }
    }

    /** 单栏内容的最大宽度：大屏居中收窄，而不是把卡片拉满。 */
    static int pageCap(Context c) {
        switch (windowClass(c)) {
            case 0: return 100000;
            case 1: return 640;
            case 2: return 760;
            case 3: return 860;
            default: return 960;
        }
    }

    /** 平板横屏/竖屏字号放大系数：屏幕越宽，字越大，否则大屏上显得空而小。 */
    static float fontScale(Context c) {
        int w = c.getResources().getConfiguration().screenWidthDp;
        if (w >= 1400) return 1.24f;
        if (w >= 1100) return 1.16f;
        if (w >= 900) return 1.10f;
        return 1f;
    }

    // ── 文本 ───────────────────────────────────────────────
    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * fontScale(c));
        v.setTextColor(color);
        v.setTypeface(font(c, s, false));
        v.setLineSpacing(0, 1.35f);
        v.setIncludeFontPadding(false);
        return v;
    }

    static TextView strong(Context c, CharSequence s, float sp, int color) {
        TextView v = text(c, s, sp, color);
        v.setTypeface(font(c, s, true));
        return v;
    }

    /** 正文：行高 1.7、象牙色。 */
    static TextView body(Context c, CharSequence s, float sp, int color) {
        TextView v = text(c, s, sp, color);
        v.setLineSpacing(0, 1.6f);
        return v;
    }

    /** 小标签：全大写、0.2em 字距、金色、居中。 */
    static TextView label(Context c, CharSequence s) {
        TextView v = text(c, upper(s), 13, Deco.GOLD);
        v.setLetterSpacing(0.2f);
        v.setGravity(Gravity.CENTER);
        v.setLineSpacing(0, 1.2f);
        v.setTypeface(font(c, s, false));
        return v;
    }

    static CharSequence upper(CharSequence s) {
        return s.toString().toUpperCase(Locale.ROOT);
    }

    // ── 容器 ───────────────────────────────────────────────
    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams full(Context c) {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams spaced(Context c, float bottomDp) {
        LinearLayout.LayoutParams lp = full(c);
        lp.bottomMargin = dp(c, bottomDp);
        return lp;
    }

    /** 居中摆放的子视图参数。 */
    static LinearLayout.LayoutParams centered(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    /** 1dp 金线。 */
    static View rule(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        v.setLayoutParams(lp);
        return v;
    }

    static View divider(Context c) {
        LinearLayout wrap = row(c);
        wrap.setGravity(Gravity.CENTER);
        wrap.addView(Deco.sunburst(c));
        LinearLayout.LayoutParams lp = full(c);
        lp.topMargin = dp(c, 22);
        lp.bottomMargin = dp(c, 22);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    // ── 卡片 ───────────────────────────────────────────────
    /** 石板蓝底 + 1dp 暗金描边 + 零圆角 + 24dp 内边距。 */
    static LinearLayout card(Context c) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, Deco.SLATE, Deco.ANTIQUE_60));
        box.setPadding(dp(c, 26), dp(c, 26), dp(c, 26), dp(c, 26));
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setMinimumHeight(dp(c, 240));
        return box;
    }

    static Drawable plate(Context c, int fill, int stroke) {
        return plate(c, fill, stroke, 1f);
    }

    static Drawable plate(Context c, int fill, int stroke, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        g.setCornerRadius(0);
        return g;
    }

    /** 紧凑卡片：状态列表这类条目用，不受最小高度约束。 */
    static LinearLayout tile(Context c) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, Deco.SLATE, Deco.ANTIQUE_40));
        box.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 16));
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        return box;
    }

    /** 象牙面板：整页最多一块，用来打破全暗。 */
    static LinearLayout ivoryPanel(Context c) {
        LinearLayout box = column(c);
        box.setBackground(plate(c, Deco.IVORY, Deco.ANTIQUE));
        box.setPadding(dp(c, 26), dp(c, 34), dp(c, 26), dp(c, 34));
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        return box;
    }

    // ── 按钮 ───────────────────────────────────────────────
    /** Deco Button：透明底、1dp 金描边、零圆角、金色文字、字距 0.2em。 */
    static TextView cta(Context c, String text) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTypeface(font(c, text, true));
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13 * fontScale(c));
        v.setLetterSpacing(0.16f);
        v.setTextColor(buttonText());
        v.setGravity(Gravity.CENTER);
        v.setBackground(buttonBg(c));
        v.setPadding(dp(c, 22), dp(c, 15), dp(c, 22), dp(c, 15));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private static Drawable buttonBg(Context c) {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.TRANSPARENT);
        normal.setStroke(Math.max(1, dp(c, 1)), Deco.GOLD);
        normal.setCornerRadius(0);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Deco.GOLD_20);
        pressed.setStroke(Math.max(1, dp(c, 1)), Deco.GOLD);
        pressed.setCornerRadius(0);

        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sl.addState(new int[]{}, normal);
        return sl;
    }

    private static android.content.res.ColorStateList buttonText() {
        return new android.content.res.ColorStateList(
                new int[][]{new int[]{android.R.attr.state_pressed}, new int[]{}},
                new int[]{Deco.IVORY, Deco.GOLD});
    }

    /** 按下压暗，给纯代码控件一点触感。 */
    static void pressable(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.setAlpha(0.75f);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.setAlpha(1f);
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    static void click(View v, final Runnable action) {
        v.setClickable(true);
        pressable(v);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { action.run(); }
        });
    }

    // ── 控件：滑杆与勾选 ──────────────────────────────────
    static SeekBar seek(Context c) {
        SeekBar sb = new SeekBar(c);
        Deco.Track base = new Deco.Track(c, Deco.ANTIQUE_40, 1f, 18f);
        Deco.Track fill = new Deco.Track(c, Deco.GOLD, 2f, 18f);
        ClipDrawable clip = new ClipDrawable(fill, Gravity.LEFT, ClipDrawable.HORIZONTAL);
        LayerDrawable track = new LayerDrawable(new Drawable[]{base, clip});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        sb.setProgressDrawable(track);
        sb.setThumb(new Deco.Diamond(c, Deco.GOLD, Deco.MIDNIGHT));
        sb.setThumbOffset(0);
        sb.setSplitTrack(false);
        sb.setBackground(null);
        sb.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        return sb;
    }

    static CheckBox check(Context c, String text) {
        CheckBox cb = new CheckBox(c);
        cb.setText(text);
        cb.setTypeface(font(c, text, false));
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14 * fontScale(c));
        cb.setTextColor(Deco.IVORY_72);
        cb.setButtonDrawable(sized(c, checkboxState(c), 20));
        cb.setButtonTintList(null);
        cb.setGravity(Gravity.CENTER);
        cb.setPadding(0, dp(c, 8), 0, dp(c, 8));
        cb.setLineSpacing(0, 1.3f);
        return cb;
    }

    interface Toggle {
        void onChecked(boolean checked);
    }

    /** 居中的勾选行：金线方框 + 文本，整行可点。 */
    static View checkRow(Context c, String text, boolean initial, final Toggle onToggle) {
        LinearLayout box = row(c);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, dp(c, 12), 0, dp(c, 12));

        final CheckBoxView mark = new CheckBoxView(c);
        mark.setChecked(initial);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(c, 18), dp(c, 18));
        mlp.rightMargin = dp(c, 12);
        box.addView(mark, mlp);
        box.addView(text(c, text, 14, Deco.IVORY_72));

        click(box, new Runnable() {
            @Override public void run() {
                mark.setChecked(!mark.isChecked());
                onToggle.onChecked(mark.isChecked());
            }
        });
        return box;
    }

    /** 自绘勾选框：零圆角方框，选中时填金并点一颗菱形。 */
    static final class CheckBoxView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private boolean checked;

        CheckBoxView(Context c) {
            super(c);
            d = Deco.density(c);
        }

        void setChecked(boolean on) {
            checked = on;
            invalidate();
        }

        boolean isChecked() {
            return checked;
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth();
            float h = getHeight();
            float s = Math.min(w, h);
            float left = (w - s) / 2f;
            float top = (h - s) / 2f;
            float lw = Math.max(1f, d);

            if (checked) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Deco.GOLD_20);
                cv.drawRect(left + lw, top + lw, left + s - lw, top + s - lw, p);
            }

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(lw);
            p.setColor(checked ? Deco.GOLD : Deco.ANTIQUE_60);
            cv.drawRect(left + lw / 2f, top + lw / 2f,
                    left + s - lw / 2f, top + s - lw / 2f, p);

            if (checked) {
                float cx = w / 2f;
                float cy = h / 2f;
                float side = s * 0.42f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(Deco.GOLD);
                cv.save();
                cv.rotate(45, cx, cy);
                cv.drawRect(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f, p);
                cv.restore();
            }
        }
    }

    /** 自适应卡片网格：列数由可用宽度与最小卡宽推出，最后一行居中。加功能不用改布局。 */
    static CardGrid cardGrid(Context c, int contentWidthDp) {
        return new CardGrid(c, contentWidthDp, 320, 24);
    }

    static final class CardGrid extends LinearLayout {
        private final Context ctx;
        private final int gapPx;
        private final int columns;
        private final int cardWidthDp;
        private LinearLayout row;
        private int inRow;

        CardGrid(Context c, int contentWidthDp, int minCardDp, float gapDp) {
            super(c);
            ctx = c;
            setOrientation(VERTICAL);
            gapPx = dp(c, gapDp);
            columns = Math.max(1, Math.round((contentWidthDp + gapDp) / (minCardDp + gapDp)));
            cardWidthDp = (contentWidthDp - (columns - 1) * Math.round(gapDp)) / columns;
        }

        int columns() { return columns; }

        int cardWidthDp() { return cardWidthDp; }

        void addCard(View v) {
            if (row == null || inRow == columns) {
                row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                if (getChildCount() > 0) rlp.topMargin = gapPx;
                addView(row, rlp);
                inRow = 0;
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(ctx, cardWidthDp), LinearLayout.LayoutParams.MATCH_PARENT);
            if (inRow > 0) lp.leftMargin = gapPx;
            row.addView(v, lp);
            inRow++;
        }
    }

    /** 大屏上按钮不拉满整行：窄屏铺满，宽屏固定 340dp 居中。 */
    static LinearLayout.LayoutParams actionLp(Context c) {
        int w = windowClass(c) == 0
                ? LinearLayout.LayoutParams.MATCH_PARENT : dp(c, 340);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                w, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    /** 面板类容器：窄屏铺满，宽屏固定最大宽度居中。 */
    static LinearLayout.LayoutParams panelLp(Context c, float maxDp) {
        int w = windowClass(c) == 0
                ? LinearLayout.LayoutParams.MATCH_PARENT : dp(c, maxDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                w, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    /** 表单类控件（滑杆）同理：窄屏铺满，宽屏 520dp 居中。 */
    static LinearLayout.LayoutParams fieldLp(Context c) {
        int w = windowClass(c) == 0
                ? LinearLayout.LayoutParams.MATCH_PARENT : dp(c, 520);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                w, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    /** 动态改文本时同步修正字体（中文走宋体，纯拉丁走 Cinzel）。 */
    static void put(TextView v, CharSequence s, boolean bold) {
        v.setText(s);
        v.setTypeface(font(v.getContext(), s, bold));
    }

    private static Drawable checkboxState(Context c) {
        GradientDrawable off = new GradientDrawable();
        off.setColor(Color.TRANSPARENT);
        off.setStroke(Math.max(1, dp(c, 1)), Deco.ANTIQUE_60);
        off.setCornerRadius(0);

        GradientDrawable on = new GradientDrawable();
        on.setColor(Deco.GOLD_12);
        on.setStroke(Math.max(1, dp(c, 1)), Deco.GOLD);
        on.setCornerRadius(0);

        LayerDrawable onLayer = new LayerDrawable(
                new Drawable[]{on, new Deco.Diamond(c, Deco.GOLD, 0)});
        onLayer.setLayerInset(1, dp(c, 5), dp(c, 5), dp(c, 5), dp(c, 5));

        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_checked}, onLayer);
        sl.addState(new int[]{}, off);
        return sl;
    }

    private static Drawable sized(Context c, final Drawable inner, float dip) {
        final int px = dp(c, dip);
        return new Drawable() {
            @Override public void draw(Canvas cv) {
                inner.setBounds(getBounds());
                inner.draw(cv);
            }
            @Override public void setAlpha(int a) { inner.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter cf) { inner.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
        };
    }

    // ── 页面骨架 ──────────────────────────────────────────
    static final class Page {
        ScrollView scroll;
        LinearLayout root;
        /** 框内可用的内容宽度（dp）：width 减去两层各 20dp 内边距。 */
        int contentWidthDp;
    }

    static Page page(Activity a) {
        Page p = new Page();

        p.scroll = new ScrollView(a);
        p.scroll.setBackground(Deco.backdrop(a));
        p.scroll.setFillViewport(true);
        p.scroll.setVerticalScrollBarEnabled(false);

        android.view.Window w = a.getWindow();
        w.setStatusBarColor(Deco.MIDNIGHT);
        w.setNavigationBarColor(Deco.MIDNIGHT);
        int flags = w.getDecorView().getSystemUiVisibility();
        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);

        p.root = column(a);
        p.root.setPadding(dp(a, 20), dp(a, 22), dp(a, 20), dp(a, 24));

        LinearLayout framed = column(a);
        GradientDrawable plate = new GradientDrawable();
        plate.setColor(Deco.MIDNIGHT);
        plate.setCornerRadius(0);
        framed.setBackground(new LayerDrawable(new Drawable[]{plate, Deco.frame(a)}));
        framed.setPadding(dp(a, 20), dp(a, 22), dp(a, 20), dp(a, 26));
        framed.addView(p.root, full(a));

        // 按窗口类别给页边距与内容上限：大屏居中收窄，不拉伸
        int screenW = a.getResources().getConfiguration().screenWidthDp;
        int margin = pageMargin(a);
        int width = Math.min(screenW - margin * 2, pageCap(a));
        width = Math.max(width, 320);
        p.contentWidthDp = width - 80;

        final FrameLayout holder = new FrameLayout(a);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(a, width), FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(a, 24);
        holder.addView(framed, lp);

        p.scroll.addView(holder, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        return p;
    }

    /** 详情页顶部：返回小标签 + 居中标题 + 说明 + 放射分隔。 */
    static void header(Activity a, Page p, String crumb, String title, String caption) {
        if (crumb != null) {
            TextView back = label(a, "<  " + crumb);
            back.setPadding(0, dp(a, 2), 0, dp(a, 16));
            back.setClickable(true);
            pressable(back);
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { a.finish(); }
            });
            p.root.addView(back);
        }

        TextView t = strong(a, title, 28, Deco.IVORY);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.14f);
        t.setLineSpacing(0, 1.15f);
        p.root.addView(t);

        if (caption != null) {
            TextView cap = body(a, caption, 13, Deco.IVORY_45);
            cap.setGravity(Gravity.CENTER);
            cap.setPadding(0, dp(a, 10), 0, 0);
            p.root.addView(cap);
        }

        p.root.addView(divider(a));
    }

    /** 居中分区标签：两侧各一段金线。 */
    static void sectionLabel(Context c, LinearLayout parent, String label) {
        LinearLayout r = row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 26), 0, dp(c, 14));

        View left = new View(c);
        left.setBackgroundColor(Deco.ANTIQUE_40);
        LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(
                0, Math.max(1, dp(c, 1)), 1f);
        side.gravity = Gravity.CENTER_VERTICAL;
        r.addView(left, side);

        TextView t = label(c, label);
        t.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        r.addView(t);

        View right = new View(c);
        right.setBackgroundColor(Deco.ANTIQUE_40);
        r.addView(right, new LinearLayout.LayoutParams(0, Math.max(1, dp(c, 1)), 1f));

        parent.addView(r);
    }

    static void footer(Activity a, Page p, String text) {
        LinearLayout wrap = column(a);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(0, dp(a, 26), 0, 0);
        wrap.addView(rule(a, Deco.ANTIQUE_40), new LinearLayout.LayoutParams(
                dp(a, 56), Math.max(1, dp(a, 1))));
        TextView t = label(a, text);
        t.setTextColor(Deco.IVORY_28);
        t.setPadding(0, dp(a, 14), 0, 0);
        wrap.addView(t);
        p.root.addView(wrap);
    }
}
