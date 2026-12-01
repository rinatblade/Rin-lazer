package com.rin.lazer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** График частотной характеристики (плавная кривая по 10 полосам). */
final class CurveView extends View {

    private final boolean mini;
    private final float d;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path area = new Path();
    private float[] cur = new float[10];
    private float[] from = new float[10];
    private float[] to = new float[10];
    private ValueAnimator va;
    private int accent = 0xFFFFFFFF;

    CurveView(Context c, boolean mini) {
        super(c);
        this.mini = mini;
        d = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeWidth((mini ? 1.6f : 2.6f) * d);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(1f);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize(10 * d);
        txt.setColor(Palette.SUB);
    }

    void setStyle(int accent, Typeface tf) {
        this.accent = accent;
        line.setColor(accent);
        dot.setColor(accent);
        grid.setColor(0x22FFFFFF);
        if (tf != null) {
            txt.setTypeface(tf);
        }
        rebuildShader();
        invalidate();
    }

    void setGains(float[] g, boolean animate) {
        if (va != null) {
            va.cancel();
        }
        System.arraycopy(cur, 0, from, 0, 10);
        System.arraycopy(g, 0, to, 0, 10);
        if (!animate || !isAttachedToWindow()) {
            System.arraycopy(g, 0, cur, 0, 10);
            invalidate();
            return;
        }
        va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(350);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                for (int i = 0; i < 10; i++) {
                    cur[i] = from[i] + (to[i] - from[i]) * t;
                }
                invalidate();
            }
        });
        va.start();
    }

    private void rebuildShader() {
        int h = getHeight();
        if (h == 0) {
            return;
        }
        fill.setShader(new LinearGradient(0, 0, 0, h,
                Palette.alpha(accent, mini ? 70 : 90), Palette.alpha(accent, 0), Shader.TileMode.CLAMP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        rebuildShader();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (va != null) {
            va.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float padX = (mini ? 4 : 14) * d;
        float top = (mini ? 4 : 8) * d;
        float bottom = h - (mini ? 4 : 20) * d;
        float[] xs = new float[10];
        float[] ys = new float[10];
        for (int i = 0; i < 10; i++) {
            xs[i] = padX + (w - 2 * padX) * i / 9f;
            float v = Math.max(-12f, Math.min(12f, cur[i]));
            ys[i] = top + (bottom - top) * (1f - (v + 12f) / 24f);
        }
        if (!mini) {
            float[] marks = {12, 6, 0, -6, -12};
            for (float m : marks) {
                float y = top + (bottom - top) * (1f - (m + 12f) / 24f);
                grid.setAlpha(m == 0 ? 90 : 40);
                canvas.drawLine(padX, y, w - padX, y, grid);
            }
            for (int i = 0; i < 10; i++) {
                canvas.drawText(EqEngine.LABEL[i], xs[i], h - 5 * d, txt);
            }
        }
        path.reset();
        path.moveTo(xs[0], ys[0]);
        for (int i = 0; i < 9; i++) {
            float x0 = xs[Math.max(0, i - 1)];
            float y0 = ys[Math.max(0, i - 1)];
            float x3 = xs[Math.min(9, i + 2)];
            float y3 = ys[Math.min(9, i + 2)];
            float c1x = xs[i] + (xs[i + 1] - x0) / 6f;
            float c1y = ys[i] + (ys[i + 1] - y0) / 6f;
            float c2x = xs[i + 1] - (x3 - xs[i]) / 6f;
            float c2y = ys[i + 1] - (y3 - ys[i]) / 6f;
            path.cubicTo(c1x, c1y, c2x, c2y, xs[i + 1], ys[i + 1]);
        }
        area.set(path);
        area.lineTo(xs[9], bottom);
        area.lineTo(xs[0], bottom);
        area.close();
        canvas.drawPath(area, fill);
        canvas.drawPath(path, line);
        if (!mini) {
            for (int i = 0; i < 10; i++) {
                canvas.drawCircle(xs[i], ys[i], 3 * d, dot);
            }
        }
    }
}
