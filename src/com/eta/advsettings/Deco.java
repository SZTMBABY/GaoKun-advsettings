package com.eta.advsettings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * 装饰艺术（Art Deco）风格底座：配色、字体与自绘装饰。
 * 规则：深夜蓝底 + 金线、零圆角、严格居中、衬线标题、宽字距。
 */
final class Deco {
    private Deco() {}

    // ── 配色 ───────────────────────────────────────────────
    static final int GOLD = 0xFFD4AF37;
    static final int ANTIQUE = 0xFFC9A227;
    static final int MIDNIGHT = 0xFF1A1A2E;
    static final int SLATE = 0xFF2D2D44;
    static final int IVORY = 0xFFF5F5DC;
    static final int EMERALD = 0xFF4BC542;

    static final int IVORY_72 = 0xB8F5F5DC;
    static final int IVORY_45 = 0x73F5F5DC;
    static final int IVORY_28 = 0x47F5F5DC;
    static final int ANTIQUE_60 = 0x99C9A227;
    static final int ANTIQUE_40 = 0x66C9A227;
    static final int GOLD_12 = 0x1FD4AF37;
    static final int GOLD_20 = 0x33D4AF37;
    static final int DANGER = 0xFFCB6B5B;

    // ── 字体 ───────────────────────────────────────────────
    private static Typeface cinzelRegular;
    private static Typeface cinzelBold;

    static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    /** Cinzel 只含拉丁字形；中文请用 serif，见 {@link Ui#font}。 */
    static Typeface cinzel(Context c, boolean bold) {
        if (bold) {
            if (cinzelBold == null) cinzelBold = loadCinzel(c, 700);
            return cinzelBold;
        }
        if (cinzelRegular == null) cinzelRegular = loadCinzel(c, 400);
        return cinzelRegular;
    }

    private static Typeface loadCinzel(Context c, int weight) {
        try {
            Typeface.Builder b = new Typeface.Builder(c.getAssets(), "Cinzel.ttf");
            b.setFontVariationSettings("'wght' " + weight);
            return b.build();
        } catch (Throwable t) {
            return Typeface.create(Typeface.SERIF, weight >= 700 ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    static Typeface serif(boolean bold) {
        return Typeface.create("serif", bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    // ── 金框（页面 / 内容块的框式构图）────────────────────
    static Drawable frame(Context c) {
        return new Frame(c);
    }

    /** 两层 1dp 金线 + 四角 12dp 斜切角饰；上下线比左右粗一档。 */
    static final class Frame extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        Frame(Context c) {
            d = density(c);
            p.setStyle(Paint.Style.STROKE);
        }

        private int px(float dip) {
            return Math.max(1, Math.round(dip * d));
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            int s = px(1f);
            int t = px(2f);

            p.setColor(GOLD);
            p.setStrokeWidth(t);
            cv.drawLine(b.left + t / 2f, b.top + t / 2f, b.right - t / 2f, b.top + t / 2f, p);
            cv.drawLine(b.left + t / 2f, b.bottom - t / 2f, b.right - t / 2f, b.bottom - t / 2f, p);
            p.setStrokeWidth(s);
            cv.drawLine(b.left + s / 2f, b.top, b.left + s / 2f, b.bottom, p);
            cv.drawLine(b.right - s / 2f, b.top, b.right - s / 2f, b.bottom, p);

            float in = d * 8f;
            RectF ir = new RectF(b.left + in, b.top + in, b.right - in, b.bottom - in);
            p.setColor(ANTIQUE_60);
            p.setStrokeWidth(s);
            cv.drawRect(ir, p);

            p.setColor(GOLD);
            float k = d * 12f;
            cv.drawLine(ir.left, ir.top + k, ir.left + k, ir.top, p);
            cv.drawLine(ir.right, ir.top + k, ir.right - k, ir.top, p);
            cv.drawLine(ir.left, ir.bottom - k, ir.left + k, ir.bottom, p);
            cv.drawLine(ir.right, ir.bottom - k, ir.right - k, ir.bottom, p);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ── 页面背景：深夜蓝 + 底部放射水印（内容少时不至于空一片）──────
    static Drawable backdrop(Context c) {
        return new Backdrop(c);
    }

    static final class Backdrop extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        Backdrop(Context c) {
            d = density(c);
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            p.setStyle(Paint.Style.FILL);
            p.setColor(MIDNIGHT);
            cv.drawRect(b, p);

            float cx = b.centerX();
            float cy = b.bottom + d * 60;
            float r = Math.min(b.width() * 0.46f, b.height() * 0.52f);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, d));
            p.setColor(0x0CD4AF37);
            for (int i = 0; i <= 18; i++) {
                double a = Math.toRadians(180 + i * 10);
                cv.drawLine(cx, cy,
                        cx + (float) (Math.cos(a) * r), cy + (float) (Math.sin(a) * r), p);
            }

            float arcR = r * 0.62f;
            p.setColor(0x14C9A227);
            cv.drawArc(new RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR), 180, 180, false, p);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ── 扇形装饰（卡片顶部）────────────────────────────────
    static View fan(Context c) {
        return new Fan(c);
    }

    static final class Fan extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        Fan(Context c) {
            super(c);
            d = density(c);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(GOLD);
            p.setStrokeWidth(Math.max(1f, Math.round(d)));
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            float k = Ui.fontScale(getContext());
            int w = Math.round(72 * d * k);
            int h = Math.round(26 * d * k);
            setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float base = h - Math.max(1f, d);
            float r = Math.min(w / 2f - 2 * d, h - 2.5f * d);
            if (r <= 0) return;

            for (int i = 0; i <= 8; i++) {
                double a = Math.toRadians(-165 + i * 18.75);
                cv.drawLine(cx, base,
                        cx + (float) (Math.cos(a) * r), base + (float) (Math.sin(a) * r), p);
            }
            RectF arc = new RectF(cx - r, base - r, cx + r, base + r);
            cv.drawArc(arc, 195, 150, false, p);
        }
    }

    // ── 放射分隔（签名装饰，单屏最多两处）──────────────────
    static View sunburst(Context c) {
        return new Sunburst(c);
    }

    static final class Sunburst extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        Sunburst(Context c) {
            super(c);
            d = density(c);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(ANTIQUE_60);
            p.setStrokeWidth(Math.max(1f, Math.round(d)));
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = Math.round(200 * d);
            int h = Math.round(26 * d);
            setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth();
            float cx = w / 2f;
            float y = getHeight() / 2f - 3 * d;
            float half = Math.min(w / 2f - 2 * d, 95 * d);

            p.setColor(ANTIQUE_60);
            cv.drawLine(cx - half, y, cx + half, y, p);

            p.setColor(GOLD);
            for (int i = -4; i <= 4; i++) {
                double a = Math.toRadians(90 + i * 12);
                float len = d * (i == 0 ? 16 : 10);
                cv.drawLine(cx, y, cx + (float) (Math.cos(a) * len), y + (float) (Math.sin(a) * len), p);
            }
        }
    }

    // ── 滑杆轨道 / 菱形滑块 ───────────────────────────────
    static final class Track extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final int color;
        private final float thickDp;
        private final float heightDp;

        Track(Context c, int color, float thickDp, float heightDp) {
            this.d = density(c);
            this.color = color;
            this.thickDp = thickDp;
            this.heightDp = heightDp;
            p.setColor(color);
            p.setStyle(Paint.Style.FILL);
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            float th = Math.max(1f, thickDp * d);
            float y = b.centerY();
            cv.drawRect(b.left, y - th / 2f, b.right, y + th / 2f, p);
        }

        @Override public int getIntrinsicHeight() { return Math.round(heightDp * d); }
        @Override public int getIntrinsicWidth() { return Math.round(120 * d); }
        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class Diamond extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final int fill;
        private final int edge;

        Diamond(Context c, int fill, int edge) {
            this.d = density(c);
            this.fill = fill;
            this.edge = edge;
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            float cx = b.centerX();
            float cy = b.centerY();
            float side = Math.min(b.width(), b.height()) * 0.60f;
            cv.save();
            cv.rotate(45, cx, cy);
            if (edge != 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, d));
                p.setColor(edge);
                cv.drawRect(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            cv.drawRect(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f, p);
            cv.restore();
        }

        @Override public int getIntrinsicWidth() { return Math.round(16 * d); }
        @Override public int getIntrinsicHeight() { return Math.round(16 * d); }
        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
