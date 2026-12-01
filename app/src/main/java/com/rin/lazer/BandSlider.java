package com.rin.lazer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** Вертикальный регулятор полосы эквалайзера: от -12 до +12 дБ. */
final class BandSlider extends View {

    interface Listener {
        void onChange(int index, float value);
    }

    private static final float MAX = 12f;
    private final int index;
    private final String label;
    private final float d;
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobIn = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float value;
    private Listener listener;

    BandSlider(Context c, int index) {
        super(c);
        this.index = index;
        this.label = EqEngine.LABEL[index];
        d = c.getResources().getDisplayMetrics().density;
        track.setColor(0x33FFFFFF);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize(11 * d);
        txt.setColor(Palette.SUB);
        valTxt.setTextAlign(Paint.Align.CENTER);
        valTxt.setTextSize(11 * d);
        knobIn.setColor(0xFF101216);
    }

    void setStyle(int accent, Typeface tf) {
        fill.setColor(accent);
        knob.setColor(accent);
        valTxt.setColor(Palette.TEXT);
        if (tf != null) {
            txt.setTypeface(tf);
            valTxt.setTypeface(tf);
        }
        invalidate();
    }

    void setListener(Listener l) {
        listener = l;
    }

    void setValue(float v) {
        value = Math.max(-MAX, Math.min(MAX, v));
        invalidate();
    }

    private float trackTop() {
        return 22 * d;
    }

    private float trackBottom() {
        return getHeight() - 24 * d;
    }

    private float yFor(float v) {
        float t = trackTop();
        float b = trackBottom();
        return t + (b - t) * (1f - (v + MAX) / (2 * MAX));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float tw = 4 * d;
        rect.set(cx - tw / 2, trackTop(), cx + tw / 2, trackBottom());
        canvas.drawRoundRect(rect, tw, tw, track);
        float y = yFor(value);
        float y0 = yFor(0);
        rect.set(cx - tw / 2, Math.min(y, y0), cx + tw / 2, Math.max(y, y0));
        canvas.drawRoundRect(rect, tw, tw, fill);
        canvas.drawRect(cx - 7 * d, y0 - 0.5f * d, cx - 3 * d, y0 + 0.5f * d, track);
        canvas.drawRect(cx + 3 * d, y0 - 0.5f * d, cx + 7 * d, y0 + 0.5f * d, track);
        canvas.drawCircle(cx, y, 9 * d, knob);
        canvas.drawCircle(cx, y, 4.5f * d, knobIn);
        String vs = (value > 0 ? "+" : "") + (value == Math.round(value) ? String.valueOf((int) value) : String.valueOf(value));
        canvas.drawText(vs, cx, 14 * d, valTxt);
        canvas.drawText(label, cx, getHeight() - 7 * d, txt);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            float t = trackTop();
            float b = trackBottom();
            float f = 1f - (e.getY() - t) / (b - t);
            float v = f * 2 * MAX - MAX;
            v = Math.round(Math.max(-MAX, Math.min(MAX, v)) * 2f) / 2f;
            if (v != value) {
                value = v;
                invalidate();
                if (listener != null) {
                    listener.onChange(index, v);
                }
            }
            return true;
        }
        return a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL;
    }
}
