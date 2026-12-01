package com.rin.lazer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Фон: тёмный градиент, медленно плывущие свечения и лазерный луч. */
final class BackgroundView extends View {

    private final Paint bgPaint = new Paint();
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint();
    private Palette.Theme th = Palette.ALL[0];
    private boolean animate = true;
    private float frac;
    private ValueAnimator va;
    private RadialGradient[] glows = new RadialGradient[3];
    private float[] radii = new float[3];
    private LinearGradient bg;
    private LinearGradient beam;

    BackgroundView(Context c) {
        super(c);
    }

    void setTheme(Palette.Theme t, boolean anim) {
        th = t;
        animate = anim;
        build();
        updateAnimator();
        invalidate();
    }

    private void build() {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        bg = new LinearGradient(0, 0, 0, h, th.top, th.bottom, Shader.TileMode.CLAMP);
        int[] cols = {th.accent, th.accent2, th.accent};
        float[] rs = {0.65f, 0.8f, 0.5f};
        int[] al = {70, 55, 40};
        for (int i = 0; i < 3; i++) {
            radii[i] = Math.max(w, h) * rs[i];
            glows[i] = new RadialGradient(0, 0, radii[i],
                    Palette.alpha(cols[i], al[i]), Palette.alpha(cols[i], 0), Shader.TileMode.CLAMP);
        }
        beam = new LinearGradient(0, 0, w, 0,
                new int[]{Palette.alpha(th.accent, 0), Palette.alpha(th.accent, 150), Palette.alpha(th.accent, 0)},
                null, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        build();
    }

    private void updateAnimator() {
        if (va != null) {
            va.cancel();
            va = null;
        }
        if (!animate || !isAttachedToWindow() || getWindowVisibility() != VISIBLE) {
            return;
        }
        va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(60000);
        va.setRepeatCount(ValueAnimator.INFINITE);
        va.setInterpolator(new LinearInterpolator());
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                frac = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        va.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimator();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (va != null) {
            va.cancel();
            va = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimator();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (bg == null) {
            return;
        }
        bgPaint.setShader(bg);
        canvas.drawRect(0, 0, w, h, bgPaint);
        double ph = frac * 2 * Math.PI;
        for (int i = 0; i < 3; i++) {
            float x = (float) (w * (0.5 + 0.4 * Math.sin(ph * (i % 2 + 1) + i * 2.1)));
            float y = (float) (h * (0.5 + 0.4 * Math.cos(ph * (i % 2 + 1) + i * 1.3)));
            canvas.save();
            canvas.translate(x, y);
            glowPaint.setShader(glows[i]);
            canvas.drawCircle(0, 0, radii[i], glowPaint);
            canvas.restore();
        }
        if (animate) {
            float y = h * ((frac * 8f) % 1f);
            canvas.save();
            canvas.translate(0, y);
            beamPaint.setShader(beam);
            canvas.drawRect(0, 0, w, 2f * getResources().getDisplayMetrics().density, beamPaint);
            canvas.restore();
        }
    }
}
