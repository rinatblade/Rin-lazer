package com.rin.lazer;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Большая кнопка включения с пульсирующими кольцами. */
final class PowerButton extends View {

    private final float d;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private int accent = 0xFFFFFFFF;
    private boolean on;
    private boolean animate = true;
    private float pulse;
    private ValueAnimator va;

    PowerButton(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3 * d);
        pulsePaint.setStyle(Paint.Style.STROKE);
        pulsePaint.setStrokeWidth(2 * d);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeWidth(5 * d);
        icon.setStrokeCap(Paint.Cap.ROUND);
        setClickable(true);
    }

    void setStyle(int accent, boolean animate) {
        this.accent = accent;
        this.animate = animate;
        update();
    }

    void setOn(boolean on) {
        this.on = on;
        update();
    }

    private void update() {
        if (va != null) {
            va.cancel();
            va = null;
        }
        if (on && animate && isAttachedToWindow()) {
            va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(2200);
            va.setRepeatCount(ValueAnimator.INFINITE);
            va.setInterpolator(new LinearInterpolator());
            va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    pulse = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            va.start();
        }
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        update();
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
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - 14 * d;
        int col = on ? accent : 0xFF6B7380;
        if (on && va != null) {
            for (int k = 0; k < 2; k++) {
                float f = (pulse + k * 0.5f) % 1f;
                pulsePaint.setColor(Palette.alpha(accent, (int) ((1f - f) * 140)));
                canvas.drawCircle(cx, cy, r * (1f + 0.22f * f), pulsePaint);
            }
        }
        disc.setShader(new RadialGradient(cx, cy, r,
                on ? Palette.alpha(accent, 90) : 0x33FFFFFF, 0xCC0A0B0D, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r, disc);
        ring.setColor(col);
        canvas.drawCircle(cx, cy, r, ring);
        icon.setColor(col);
        float ir = r * 0.38f;
        oval.set(cx - ir, cy - ir, cx + ir, cy + ir);
        canvas.drawArc(oval, -50f, 280f, false, icon);
        canvas.drawLine(cx, cy - r * 0.48f, cx, cy - r * 0.06f, icon);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return super.onTouchEvent(e);
    }
}
