package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** A hand-drawn slider: uppercase micro-label, live value, gold knob. */
public class SliderView extends View {

    public interface OnChange {
        void onChange(SliderView v, float value, boolean committed);
    }

    private final String label;
    private final float min;
    private final float max;
    private final boolean bipolar;
    private float value;
    private OnChange callback;

    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobInner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private final float inset;
    private final float trackH;
    private final float knobR;
    private final float labelY;
    private final float trackY;

    public SliderView(Context c, String label, float min, float max, boolean bipolar) {
        super(c);
        this.label = label;
        this.min = min;
        this.max = max;
        this.bipolar = bipolar;
        inset = Theme.dp(c, 9);
        trackH = Theme.dp(c, 3);
        knobR = Theme.dp(c, 8);
        labelY = Theme.dp(c, 14);
        trackY = Theme.dp(c, 34);

        labelPaint.setColor(Theme.TEXT_DIM);
        labelPaint.setTextSize(Theme.dp(c, 9.5f));
        labelPaint.setLetterSpacing(0.18f);
        labelPaint.setTypeface(Theme.medium());
        valuePaint.setColor(Theme.ACCENT);
        valuePaint.setTextSize(Theme.dp(c, 10.5f));
        valuePaint.setTextAlign(Paint.Align.RIGHT);
        valuePaint.setTypeface(Theme.medium());
        trackPaint.setColor(Theme.TRACK);
        fillPaint.setColor(Theme.ACCENT);
        knobPaint.setColor(Theme.ACCENT);
        knobInner.setColor(Theme.BG);
        tickPaint.setColor(0x33FFFFFF);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setOnChange(OnChange cb) { callback = cb; }

    public void setValue(float v) {
        value = Math.max(min, Math.min(max, v));
        invalidate();
    }

    public float getValue() { return value; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Theme.dpi(getContext(), 48));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        c.drawText(label.toUpperCase(), 0f, labelY, labelPaint);
        c.drawText(format(value), w, labelY, valuePaint);

        float left = inset;
        float right = w - inset;
        float mid = (left + right) / 2f;
        rect.set(left, trackY - trackH / 2f, right, trackY + trackH / 2f);
        float r = trackH / 2f;
        c.drawRoundRect(rect, r, r, trackPaint);

        float t = (value - min) / (max - min);
        float x = left + t * (right - left);
        float from = bipolar ? mid : left;
        if (Math.abs(x - from) > 0.5f) {
            rect.set(Math.min(from, x), trackY - trackH / 2f, Math.max(from, x), trackY + trackH / 2f);
            c.drawRoundRect(rect, r, r, fillPaint);
        }
        if (bipolar) c.drawRect(mid - 0.5f, trackY - Theme.dp(getContext(), 5), mid + 0.5f, trackY + Theme.dp(getContext(), 5), tickPaint);
        c.drawCircle(x, trackY, knobR, knobPaint);
        c.drawCircle(x, trackY, knobR * 0.34f, knobInner);
    }

    private String format(float v) {
        int n = Math.round(v);
        if (bipolar) {
            if (n > 0) return "+" + n;
            if (n < 0) return "\u2212" + Math.abs(n);
            return "0";
        }
        return String.valueOf(n);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float left = inset;
        float right = getWidth() - inset;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE: {
                float t = (e.getX() - left) / Math.max(1f, right - left);
                t = Math.max(0f, Math.min(1f, t));
                float v = min + t * (max - min);
                if (bipolar && Math.abs(v) < 4f) v = 0f;
                if (!bipolar) v = Math.round(v);
                if (v != value) {
                    value = v;
                    invalidate();
                    if (callback != null) callback.onChange(this, value, false);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (callback != null) callback.onChange(this, value, true);
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
