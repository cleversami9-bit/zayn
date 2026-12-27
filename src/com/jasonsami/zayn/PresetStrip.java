package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

/** Horizontally scrolling strip of live thumbnails, one per preset. */
public class PresetStrip extends View {

    public interface OnPick {
        void onPick(int index);
    }

    private Bitmap[] thumbs;
    private String[] names = new String[0];
    private int selected;
    private float scroll;
    private float downX;
    private float downScroll;
    private boolean dragging;
    private OnPick onPick;

    private final Paint imgPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF box = new RectF();
    private final int slop;

    private final float chip;
    private final float gap;
    private final float top;
    private final float labelGap;

    public PresetStrip(Context c) {
        super(c);
        chip = Theme.dp(c, 60);
        gap = Theme.dp(c, 11);
        top = Theme.dp(c, 8);
        labelGap = Theme.dp(c, 20);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Theme.dp(c, 1.8f));
        ringPaint.setColor(Theme.ACCENT);
        emptyPaint.setColor(Theme.SURFACE_HI);
        labelPaint.setTextSize(Theme.dp(c, 10));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Theme.regular());
        slop = (int) Theme.dp(c, 6);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setThumbs(Bitmap[] t) {
        thumbs = t;
        invalidate();
    }

    public void setNames(String[] n) {
        names = n == null ? new String[0] : n;
        invalidate();
    }

    public void setSelected(int index) {
        selected = index;
        invalidate();
    }

    public void setOnPick(OnPick p) { onPick = p; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Theme.dpi(getContext(), 104));
    }

    private int count() {
        return Math.max(names.length, thumbs == null ? 0 : thumbs.length);
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = count();
        if (n == 0) return;
        for (int i = 0; i < n; i++) {
            float left = i * (chip + gap) - scroll;
            if (left > getWidth() || left + chip < 0) continue;
            box.set(left, top, left + chip, top + chip);
            clip.reset();
            clip.addRoundRect(box, Theme.dp(getContext(), 13), Theme.dp(getContext(), 13), Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            c.drawRect(box, emptyPaint);
            Bitmap b = thumbs != null && i < thumbs.length ? thumbs[i] : null;
            if (b != null && !b.isRecycled()) {
                float s = Math.max(chip / b.getWidth(), chip / b.getHeight());
                float dw = b.getWidth() * s, dh = b.getHeight() * s;
                float dx = box.left + (chip - dw) / 2f;
                float dy = box.top + (chip - dh) / 2f;
                c.drawBitmap(b, null, new RectF(dx, dy, dx + dw, dy + dh), imgPaint);
            }
            c.restore();
            if (i == selected) c.drawRoundRect(box, Theme.dp(getContext(), 13), Theme.dp(getContext(), 13), ringPaint);
            if (i < names.length) {
                labelPaint.setColor(i == selected ? Theme.ACCENT : Theme.TEXT_DIM);
                c.drawText(names[i], left + chip / 2f, top + chip + labelGap, labelPaint);
            }
        }
    }

    private float contentWidth() {
        int n = count();
        return n == 0 ? 0 : n * (chip + gap) - gap;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        ViewParent p = getParent();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downScroll = scroll;
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                if (!dragging && Math.abs(dx) > slop) {
                    dragging = true;
                    if (p != null) p.requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    float maxScroll = Math.max(0f, contentWidth() - getWidth());
                    scroll = Math.max(0f, Math.min(maxScroll, downScroll - dx));
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (!dragging) {
                    int idx = (int) Math.floor((e.getX() + scroll) / (chip + gap));
                    if (idx >= 0 && idx < count() && onPick != null) onPick.onPick(idx);
                }
                dragging = false;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
