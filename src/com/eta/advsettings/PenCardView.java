package com.eta.advsettings;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * 复刻 openego-hub 的配件连接弹窗（Tools/EGoTouchSettings/NotificationWindow.xaml）：
 * 336x102dp 卡片、8dp 圆角、16dp 内边距、顶部 28dp 笔图形区、12dp 间距、26dp 信息行，
 * 名称 14sp SemiBold，右侧几何电池 24x12dp（描边 1.5dp、圆角 3dp、帽 2x5dp），
 * 数值 16sp、百分号 11sp 次要色。
 */
public class PenCardView extends View {

    public static final int MODE_ATTACH = 0;
    public static final int MODE_DETACH = 1;
    public static final int MODE_FULL = 2;
    public static final int MODE_ALERT = 3;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint penPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    private final float d;
    private int mode = MODE_ATTACH;
    private int capacity = 100;
    private boolean charging = false;
    private boolean dark = true;
    private String name = "HUAWEI M-Pencil";

    public PenCardView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        dark = (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setState(int mode, int capacity, boolean charging, String name) {
        this.mode = mode;
        this.capacity = Math.max(0, Math.min(100, capacity));
        this.charging = charging;
        if (name != null && name.length() > 0) this.name = name;
        invalidate();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) (336 * d + 0.5f), (int) (84 * d + 0.5f));
    }

    @Override protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float h = getHeight();

        // 卡片
        rect.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d);
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(dark ? 0xFF2C2C2C : 0xFFF9F9F9);
        canvas.drawRoundRect(rect, h / 2f, h / 2f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(d);
        stroke.setColor(dark ? 0x1AFFFFFF : 0x1A000000);
        canvas.drawRoundRect(rect, h / 2f, h / 2f, stroke);

        // 内容块 28 笔区 + 12 间距 + 26 行 = 66dp，在卡片内垂直居中
        final float top = (h - 66 * d) / 2f;
        drawPen(canvas, w, top + 14 * d);

        // 信息行
        final float rowCenter = top + 28 * d + 12 * d + 13 * d;
        final float left = 30 * d;
        final float right = w - 30 * d;

        txt.setStyle(Paint.Style.FILL);
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTextSize(14 * d);
        // 取下提示也用和吸附弹窗一样的高亮文字，灰色太暗看不清
        txt.setColor(dark ? 0xFFFFFFFF : 0xE6000000);
        String base = name == null ? "M-Pencil" : name;
        if (base.toUpperCase().contains("HUAWEI")) base = base.replaceAll("(?i)huawei\\s*", "");
        String label;
        if (mode == MODE_DETACH) {
            label = "HUAWEI " + base.trim() + " 已取下";
        } else if (mode == MODE_FULL) {
            label = "HUAWEI " + base.trim() + " 已充满";
        } else if (mode == MODE_ALERT) {
            label = "HUAWEI " + base.trim() + " 已达 " + capacity + "%";
        } else {
            label = "HUAWEI " + base.trim();
        }
        float baseline = rowCenter - (txt.ascent() + txt.descent()) / 2f;
        if (mode == MODE_DETACH) {
            // 「已取下」不能紧贴名称：中间留 6dp，并且让整行在卡片里水平居中，
            // 左右留白相等（原来从 30dp 起排，右侧空一大截，看着偏左）。
            String head = "HUAWEI " + base.trim();
            String tail = "已取下";
            float gap = 6 * d;
            float hw = txt.measureText(head);
            float tw = txt.measureText(tail);
            float x0 = (w - (hw + gap + tw)) / 2f;
            canvas.drawText(head, x0, baseline, txt);
            canvas.drawText(tail, x0 + hw + gap, baseline, txt);
        } else {
            canvas.drawText(label, left, baseline, txt);
            drawBattery(canvas, right, rowCenter);
        }
    }

    private void drawPen(Canvas canvas, float w, float cy) {
        final float penW = 184 * d;
        final float penH = 6.5f * d;
        final float left = (w - penW) / 2f;
        final float right = left + penW;
        final float tip = 13 * d;
        final float bodyLeft = left + tip;
        final int bodyTop = dark ? 0xFFFBFBFB : 0xFF565656;
        final int bodyBottom = dark ? 0xFFC2C2C2 : 0xFF8E8E8E;

        // 笔尖：细长流线，与笔身同色系，避免看成箭头
        path.reset();
        path.moveTo(left + 0.8f * d, cy);
        path.cubicTo(left + 4 * d, cy - penH * 0.20f,
                bodyLeft - 4 * d, cy - penH * 0.42f,
                bodyLeft - d, cy - penH * 0.50f);
        path.lineTo(bodyLeft - d, cy + penH * 0.50f);
        path.cubicTo(bodyLeft - 4 * d, cy + penH * 0.42f,
                left + 4 * d, cy + penH * 0.20f,
                left + 0.8f * d, cy);
        path.close();
        penPaint.setShader(new LinearGradient(0, cy - penH / 2f, 0, cy + penH / 2f,
                dark ? 0xFFE8E8E8 : 0xFF5C5C5C, dark ? 0xFFB4B4B4 : 0xFF868686,
                Shader.TileMode.CLAMP));
        canvas.drawPath(path, penPaint);
        penPaint.setShader(null);

        // 笔身
        RectF body = new RectF(bodyLeft, cy - penH / 2f, right, cy + penH / 2f);
        penPaint.setShader(new LinearGradient(0, cy - penH / 2f, 0, cy + penH / 2f,
                bodyTop, bodyBottom, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(body, penH / 2f, penH / 2f, penPaint);
        penPaint.setShader(null);

        // 握笔区（略暗）
        penPaint.setColor(dark ? 0x14FFFFFF : 0x12000000);
        canvas.drawRoundRect(new RectF(bodyLeft + 2 * d, cy - penH / 2f,
                bodyLeft + 44 * d, cy + penH / 2f), penH / 2f, penH / 2f, penPaint);

        // 笔身分缝
        penPaint.setColor(0x22000000);
        canvas.drawRect(right - 32 * d, cy - penH / 2f, right - 30 * d, cy + penH / 2f, penPaint);

        // 尾部笔帽
        penPaint.setColor(dark ? 0xFFDCDCDC : 0xFF6A6A6A);
        canvas.drawRoundRect(new RectF(right - 13 * d, cy - penH / 2f, right, cy + penH / 2f),
                penH / 2f, penH / 2f, penPaint);

        // 顶部高光
        penPaint.setColor(dark ? 0x55FFFFFF : 0x30FFFFFF);
        canvas.drawRoundRect(new RectF(bodyLeft + 4 * d, cy - penH / 2f + 1.4f * d,
                right - 15 * d, cy - penH / 2f + 2.6f * d), d, d, penPaint);
    }

    private void drawBattery(Canvas canvas, float rightEdge, float centerY) {
        final int color = charging
                ? 0xFF6CCB5F
                : (capacity <= 20 ? 0xFFFF6B6B : (dark ? 0xE6FFFFFF : 0xE6000000));

        String value = String.valueOf(capacity);
        txt.setTextSize(16 * d);
        float valueW = txt.measureText(value);
        txt.setTextSize(11 * d);
        float unitW = txt.measureText("%");

        final float batW = 24 * d;
        final float batH = 12 * d;
        final float capW = 2 * d;
        final float capGap = 1 * d;
        final float textGap = 6 * d;
        final float unitGap = 1 * d;

        float total = batW + capGap + capW + textGap + valueW + unitGap + unitW;
        float x = rightEdge - total;
        float batTop = centerY - batH / 2f;
        float batBottom = centerY + batH / 2f;

        // 电池外壳
        RectF bat = new RectF(x, batTop, x + batW, batBottom);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f * d);
        stroke.setColor(color);
        canvas.drawRoundRect(bat, 3 * d, 3 * d, stroke);

        // 电量填充
        if (capacity > 0) {
            float innerW = (batW - 3 * d) * capacity / 100f;
            fill.setColor(color);
            fill.setAlpha(charging ? 255 : 230);
            RectF inner = new RectF(x + 1.5f * d, batTop + 1.5f * d,
                    x + 1.5f * d + innerW, batBottom - 1.5f * d);
            canvas.drawRoundRect(inner, 1 * d, 1 * d, fill);
            fill.setAlpha(255);
        }

        // 正极帽
        fill.setColor(color);
        fill.setAlpha(190);
        canvas.drawRoundRect(new RectF(bat.right + capGap, centerY - 2.5f * d,
                bat.right + capGap + capW, centerY + 2.5f * d), 1.5f * d, 1.5f * d, fill);
        fill.setAlpha(255);

        // 数值
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTextSize(16 * d);
        txt.setColor(dark ? 0xFFFFFFFF : 0xE6000000);
        float bx = bat.right + capGap + capW + textGap;
        canvas.drawText(value, bx, centerY - (txt.ascent() + txt.descent()) / 2f, txt);

        // 百分号
        txt.setTextSize(11 * d);
        txt.setColor(dark ? 0xFFB0B6BD : 0xFF6B6B6B);
        canvas.drawText("%", bx + valueW + unitGap,
                centerY - (txt.ascent() + txt.descent()) / 2f + 2 * d, txt);
    }
}
