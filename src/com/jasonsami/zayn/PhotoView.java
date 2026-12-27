package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** The canvas: shows the edited preview, rounded, on the dark surface. */
public class PhotoView extends View {
    private Bitmap bitmap;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hairPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF dst = new RectF();
    private final float radius;

    public PhotoView(Context c) {
        super(c);
        radius = Theme.dp(c, 16);
        bgPaint.setColor(Theme.SURFACE);
        hairPaint.setStyle(Paint.Style.STROKE);
        hairPaint.setStrokeWidth(Math.max(1f, Theme.dp(c, 1)));
        hairPaint.setColor(Theme.HAIR);
        textPaint.setColor(Theme.TEXT_DIM);
        textPaint.setTextSize(Theme.dp(c, 13));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Theme.regular());
        subPaint.setColor(Theme.TEXT_FAINT);
        subPaint.setTextSize(Theme.dp(c, 11));
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTypeface(Theme.regular());
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setBitmap(Bitmap b) {
        this.bitmap = b;
        invalidate();
    }

    public Bitmap getBitmap() { return bitmap; }

    /** Where the photo is actually drawn, in view coordinates. */
    public boolean getImageRect(RectF out) {
        Bitmap b = bitmap;
        if (b == null || b.isRecycled() || getWidth() <= 0 || getHeight() <= 0) return false;
        fitCenter(b, getWidth(), getHeight(), out);
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawRect(0, 0, w, h, bgPaint);
        if (bitmap != null && !bitmap.isRecycled()) {
            fitCenter(bitmap, w, h, dst);
            c.drawBitmap(bitmap, null, dst, paint);
        } else {
            float cy = h / 2f;
            c.drawText("Nothing to edit yet", w / 2f, cy - Theme.dp(getContext(), 6), textPaint);
            c.drawText("Tap here to choose a photo", w / 2f, cy + Theme.dp(getContext(), 16), subPaint);
        }
        c.restore();
        c.drawRoundRect(new RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), radius, radius, hairPaint);
    }

    private static void fitCenter(Bitmap b, int vw, int vh, RectF out) {
        float scale = Math.min(vw / (float) b.getWidth(), vh / (float) b.getHeight());
        float dw = b.getWidth() * scale;
        float dh = b.getHeight() * scale;
        float left = (vw - dw) / 2f;
        float top = (vh - dh) / 2f;
        out.set(left, top, left + dw, top + dh);
    }
}
