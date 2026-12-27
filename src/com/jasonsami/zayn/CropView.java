package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Draggable crop frame drawn over the preview: dimmed outside, gold brackets. */
public class CropView extends View {

    public interface OnCrop {
        void onCrop(float l, float t, float r, float b, boolean committed);
    }

    private static final int NONE = 0, MOVE = 1, TL = 2, TR = 3, BL = 4, BR = 5;

    private final PhotoView photo;
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bracket = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF img = new RectF();
    private final RectF box = new RectF();

    private float l = 0f, t = 0f, r = 1f, b = 1f;
    private float aspect; // width/height in image pixels, 0 = free
    private int mode = NONE;
    private float downX, downY, sL, sT, sR, sB;
    private float touchSlop;
    private OnCrop callback;

    public CropView(Context c, PhotoView photo) {
        super(c);
        this.photo = photo;
        dim.setColor(0xB3000000);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Theme.dp(c, 1.2f));
        border.setColor(0xCCFFFFFF);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1f, Theme.dp(c, 0.6f)));
        grid.setColor(0x40FFFFFF);
        bracket.setStyle(Paint.Style.STROKE);
        bracket.setStrokeWidth(Theme.dp(c, 3f));
        bracket.setStrokeCap(Paint.Cap.SQUARE);
        bracket.setColor(Theme.ACCENT);
        touchSlop = Theme.dp(c, 26);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setOnCrop(OnCrop cb) { callback = cb; }

    public void setCrop(float l, float t, float r, float b) {
        this.l = l; this.t = t; this.r = r; this.b = b;
        invalidate();
    }

    public void setAspect(float a) {
        aspect = a;
        if (a > 0f) applyAspect();
        invalidate();
    }

    private void applyAspect() {
        if (!photo.getImageRect(img) || aspect <= 0f) return;
        float cx = (l + r) / 2f, cy = (t + b) / 2f;
        float k = aspect * img.height() / img.width(); // (r-l)/(b-t)
        float w = r - l, h = b - t;
        if (w / h > k) w = h * k; else h = w / k;
        if (w > 1f) { w = 1f; h = w / k; }
        if (h > 1f) { h = 1f; w = h * k; }
        l = Math.max(0f, cx - w / 2f);
        t = Math.max(0f, cy - h / 2f);
        r = Math.min(1f, l + w);
        b = Math.min(1f, t + h);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!photo.getImageRect(img)) return;
        box.set(img.left + l * img.width(), img.top + t * img.height(),
                img.left + r * img.width(), img.top + b * img.height());

        c.drawRect(img.left, img.top, img.right, box.top, dim);
        c.drawRect(img.left, box.bottom, img.right, img.bottom, dim);
        c.drawRect(img.left, box.top, box.left, box.bottom, dim);
        c.drawRect(box.right, box.top, img.right, box.bottom, dim);

        c.drawRect(box, border);
        float w3 = box.width() / 3f, h3 = box.height() / 3f;
        for (int i = 1; i < 3; i++) {
            c.drawLine(box.left + w3 * i, box.top, box.left + w3 * i, box.bottom, grid);
            c.drawLine(box.left, box.top + h3 * i, box.right, box.top + h3 * i, grid);
        }
        float arm = Math.min(box.width(), box.height()) * 0.16f;
        arm = Math.max(Theme.dp(getContext(), 14), Math.min(arm, Theme.dp(getContext(), 30)));
        c.drawLine(box.left, box.top, box.left + arm, box.top, bracket);
        c.drawLine(box.left, box.top, box.left, box.top + arm, bracket);
        c.drawLine(box.right, box.top, box.right - arm, box.top, bracket);
        c.drawLine(box.right, box.top, box.right, box.top + arm, bracket);
        c.drawLine(box.left, box.bottom, box.left + arm, box.bottom, bracket);
        c.drawLine(box.left, box.bottom, box.left, box.bottom - arm, bracket);
        c.drawLine(box.right, box.bottom, box.right - arm, box.bottom, bracket);
        c.drawLine(box.right, box.bottom, box.right, box.bottom - arm, bracket);
    }

    private int pick(float x, float y) {
        if (!photo.getImageRect(img)) return NONE;
        float bx = img.left + l * img.width(), by = img.top + t * img.height();
        float ex = img.left + r * img.width(), ey = img.top + b * img.height();
        if (near(x, y, bx, by)) return TL;
        if (near(x, y, ex, by)) return TR;
        if (near(x, y, bx, ey)) return BL;
        if (near(x, y, ex, ey)) return BR;
        if (x > bx && x < ex && y > by && y < ey) return MOVE;
        return NONE;
    }

    private boolean near(float x, float y, float cx, float cy) {
        return Math.abs(x - cx) < touchSlop && Math.abs(y - cy) < touchSlop;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!photo.getImageRect(img)) return false;
        float nx = (e.getX() - img.left) / img.width();
        float ny = (e.getY() - img.top) / img.height();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mode = pick(e.getX(), e.getY());
                downX = nx;
                downY = ny;
                sL = l; sT = t; sR = r; sB = b;
                return mode != NONE;
            case MotionEvent.ACTION_MOVE: {
                if (mode == NONE) return false;
                float dx = nx - downX, dy = ny - downY;
                if (mode == MOVE) {
                    float w = sR - sL, h = sB - sT;
                    l = clamp(sL + dx, 0f, 1f - w);
                    t = clamp(sT + dy, 0f, 1f - h);
                    r = l + w;
                    b = t + h;
                } else {
                    float ax, ay, px, py;
                    if (mode == TL) { ax = sR; ay = sB; px = sL + dx; py = sT + dy; }
                    else if (mode == TR) { ax = sL; ay = sB; px = sR + dx; py = sT + dy; }
                    else if (mode == BL) { ax = sR; ay = sT; px = sL + dx; py = sB + dy; }
                    else { ax = sL; ay = sT; px = sR + dx; py = sB + dy; }
                    px = clamp(px, 0f, 1f);
                    py = clamp(py, 0f, 1f);
                    float w = Math.abs(px - ax), h = Math.abs(py - ay);
                    if (aspect > 0f) {
                        float k = aspect * img.height() / img.width();
                        if (w / Math.max(h, 0.0001f) > k) h = w / k; else w = h * k;
                        px = ax + Math.signum(px - ax) * Math.min(w, ax == 0f ? 1f : ax);
                        py = ay + Math.signum(py - ay) * Math.min(h, ay == 0f ? 1f : ay);
                        if (px < 0f) px = 0f;
                        if (px > 1f) px = 1f;
                        if (py < 0f) py = 0f;
                        if (py > 1f) py = 1f;
                    }
                    if (Math.abs(px - ax) < 0.08f) px = ax + Math.signum(px - ax == 0 ? 1 : px - ax) * 0.08f;
                    if (Math.abs(py - ay) < 0.08f) py = ay + Math.signum(py - ay == 0 ? 1 : py - ay) * 0.08f;
                    l = Math.min(ax, px);
                    r = Math.max(ax, px);
                    t = Math.min(ay, py);
                    b = Math.max(ay, py);
                }
                l = clamp(l, 0f, 1f); t = clamp(t, 0f, 1f);
                r = clamp(r, 0f, 1f); b = clamp(b, 0f, 1f);
                invalidate();
                if (callback != null) callback.onCrop(l, t, r, b, false);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode != NONE && callback != null) callback.onCrop(l, t, r, b, true);
                mode = NONE;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
