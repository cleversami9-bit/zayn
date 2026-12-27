package com.jasonsami.zayn;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.Matrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

/**
 * The whole edit pipeline. Colour work runs through a ColorMatrix on a Canvas
 * (fast, native); retouch runs as a pixel pass over a separable box blur.
 */
public final class ImageEngine {
    private ImageEngine() {}

    public static Bitmap render(Bitmap src, Params p) {
        return render(src, p, true, null, null, 0, 0);
    }

    /** includeCrop=false renders the rotated frame only, for the crop overlay. */
    public static Bitmap render(Bitmap src, Params p, boolean includeCrop) {
        return render(src, p, includeCrop, null, null, 0, 0);
    }

    /** The full pipeline: warp, beauty, geometry, grade, retouch. */
    public static Bitmap render(Bitmap src, Params p, boolean includeCrop,
                                Mesh mesh, float[] mask, int mw, int mh) {
        Bitmap work = src;
        if (p.hasWarp()) {
            Warp warp = new Warp();
            Shapes.build(warp, mesh, p, mask, mw, mh);
            if (!warp.isEmpty()) {
                Bitmap t = warp.apply(work);
                if (t != work) work = t;
            }
        }
        if (p.hasBeauty()) {
            Bitmap t = beautyPass(work, p, mesh, mask, mw, mh);
            if (t != work) work = t;
        }
        Bitmap geo = geometryPass(work, p, includeCrop);
        Bitmap base = colorPass(geo, p);
        if (geo != work && geo != src) geo.recycle();
        if (!p.needsRetouch()) return base;
        Bitmap out = retouchPass(base, p);
        base.recycle();
        return out;
    }

    private static Bitmap beautyPass(Bitmap bmp, Params p, Mesh mesh, float[] mask, int mw, int mh) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        FaceFx.eyeBright(px, w, h, mesh, p.eyeBright);
        FaceFx.eyeColour(px, w, h, mesh, p.eyeColourAmt, p.eyeColour);
        FaceFx.eyeShadow(px, w, h, mesh, p.eyeShadow, p.shadowColour);
        FaceFx.teeth(px, w, h, mesh, p.teeth);
        FaceFx.lips(px, w, h, mesh, p.lips, p.lipColour);
        FaceFx.blush(px, w, h, mesh, p.blush, p.blushColour);
        FaceFx.blemish(px, w, h, p.strokes, p.blemish);
        int fr = 250, fg = 250, fb = 248;
        if (p.bgFill == 1) { fr = 10; fg = 10; fb = 12; }
        else if (p.bgFill == 2) { fr = 120; fg = 124; fb = 128; }
        FaceFx.background(px, w, h, mask, mw, mh, p.bgBlur, p.bgCut, fr, fg, fb);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    private static Bitmap renderLegacy(Bitmap src, Params p, boolean includeCrop) {
        Bitmap geo = geometryPass(src, p, includeCrop);
        Bitmap base = colorPass(geo, p);
        if (geo != src) geo.recycle();
        if (!p.needsRetouch()) return base;
        Bitmap out = retouchPass(base, p);
        base.recycle();
        return out;
    }

    private static Bitmap geometryPass(Bitmap src, Params p, boolean includeCrop) {
        Bitmap work = src;
        if (p.rotation != 0 || p.flip) {
            Matrix m = new Matrix();
            if (p.flip) m.postScale(-1f, 1f);
            if (p.rotation != 0) m.postRotate(p.rotation);
            Bitmap t = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            if (t != src) work = t;
        }
        if (includeCrop && p.hasCrop()) {
            int w = work.getWidth();
            int h = work.getHeight();
            int x = Math.round(p.cropL * w);
            int y = Math.round(p.cropT * h);
            int cw = Math.max(1, Math.round((p.cropR - p.cropL) * w));
            int ch = Math.max(1, Math.round((p.cropB - p.cropT) * h));
            x = Math.max(0, Math.min(w - 1, x));
            y = Math.max(0, Math.min(h - 1, y));
            cw = Math.min(cw, w - x);
            ch = Math.min(ch, h - y);
            Bitmap c = Bitmap.createBitmap(work, x, y, cw, ch);
            if (work != src && c != work) work.recycle();
            work = c;
        }
        return work;
    }

    private static Bitmap colorPass(Bitmap src, Params p) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawColor(0xFF000000);
        Paint pt = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        if (!p.isNeutral()) {
            ColorMatrix m = new ColorMatrix();
            if (Math.abs(p.exposure) > 0.002f) {
                float ev = (float) Math.pow(2.0, p.exposure * 1.15);
                m.postConcat(new ColorMatrix(new float[]{
                        ev, 0, 0, 0, 0,
                        0, ev, 0, 0, 0,
                        0, 0, ev, 0, 0,
                        0, 0, 0, 1, 0}));
            }
            if (Math.abs(p.contrast) > 0.002f) {
                float c = 1f + p.contrast * 0.65f;
                float t = 128f * (1f - c);
                m.postConcat(new ColorMatrix(new float[]{
                        c, 0, 0, 0, t,
                        0, c, 0, 0, t,
                        0, 0, c, 0, t,
                        0, 0, 0, 1, 0}));
            }
            if (Math.abs(p.warmth) > 0.002f) {
                float w = p.warmth;
                m.postConcat(new ColorMatrix(new float[]{
                        1, 0, 0, 0, w * 30f,
                        0, 1, 0, 0, w * 5f,
                        0, 0, 1, 0, -w * 30f,
                        0, 0, 0, 1, 0}));
            }
            if (Math.abs(p.saturation) > 0.002f) {
                ColorMatrix s = new ColorMatrix();
                s.setSaturation(Math.max(0f, 1f + p.saturation * 0.9f));
                m.postConcat(s);
            }
            if (p.fade > 0.002f) {
                float k = p.fade * 0.34f;
                float sc = 1f - k;
                float off = k * 255f * 0.62f;
                m.postConcat(new ColorMatrix(new float[]{
                        sc, 0, 0, 0, off,
                        0, sc, 0, 0, off,
                        0, 0, sc, 0, off,
                        0, 0, 0, 1, 0}));
            }
            pt.setColorFilter(new ColorMatrixColorFilter(m));
        }
        cv.drawBitmap(src, 0, 0, pt);
        return out;
    }

    private static Bitmap retouchPass(Bitmap base, Params p) {
        int w = base.getWidth();
        int h = base.getHeight();
        int[] px = new int[w * h];
        base.getPixels(px, 0, w, 0, 0, w, h);

        float scale = Math.min(w, h) / 1000f;
        float s = Math.max(0.7f, scale);
        int smoothR = p.smooth > 0.002f ? Math.max(1, Math.round((1.5f + p.smooth * 8f) * s)) : 0;
        int[] soft = smoothR > 0 ? boxBlur(px, w, h, smoothR) : null;
        int[] edge = p.sharpen > 0.002f ? boxBlur(px, w, h, Math.max(1, Math.round(2f * s))) : null;

        float sw = Math.min(1f, p.smooth * 0.62f);
        float gw = p.glow;
        float kw = p.sharpen * 1.35f;
        int[] out = new int[px.length];

        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = (c >> 16) & 0xFF;
            int g = (c >> 8) & 0xFF;
            int b = c & 0xFF;

            if (soft != null) {
                int sm = soft[i];
                int sr = (sm >> 16) & 0xFF;
                int sg = (sm >> 8) & 0xFF;
                int sb = sm & 0xFF;
                if (sw > 0f) {
                    float diff = (Math.abs(r - sr) + Math.abs(g - sg) + Math.abs(b - sb)) / 3f;
                    float wgt = sw / (1f + diff / 11f);
                    if (wgt > 1f) wgt = 1f;
                    r += Math.round((sr - r) * wgt);
                    g += Math.round((sg - g) * wgt);
                    b += Math.round((sb - b) * wgt);
                }
                if (gw > 0f) {
                    r += Math.round((255 - r) * (sr / 255f) * gw * 0.6f);
                    g += Math.round((255 - g) * (sg / 255f) * gw * 0.6f);
                    b += Math.round((255 - b) * (sb / 255f) * gw * 0.6f);
                }
            }
            if (edge != null && kw > 0f) {
                int e = edge[i];
                r += Math.round((r - ((e >> 16) & 0xFF)) * kw);
                g += Math.round((g - ((e >> 8) & 0xFF)) * kw);
                b += Math.round((b - (e & 0xFF)) * kw);
            }
            out[i] = 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
        }

        Bitmap res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        res.setPixels(out, 0, w, 0, 0, w, h);
        return res;
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static int clampi(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** Separable box blur, two passes, integer sums. */
    static int[] boxBlur(int[] src, int w, int h, int radius) {
        int[] tmp = new int[src.length];
        int[] out = new int[src.length];
        pass(src, tmp, w, h, radius, true);
        pass(tmp, out, w, h, radius, false);
        return out;
    }

    private static void pass(int[] in, int[] out, int w, int h, int r, boolean horizontal) {
        int len = horizontal ? w : h;
        int lines = horizontal ? h : w;
        int div = r * 2 + 1;
        for (int l = 0; l < lines; l++) {
            int sumR = 0, sumG = 0, sumB = 0;
            for (int k = -r; k <= r; k++) {
                int kk = clampi(k, 0, len - 1);
                int c = in[horizontal ? (l * w + kk) : (kk * w + l)];
                sumR += (c >> 16) & 0xFF;
                sumG += (c >> 8) & 0xFF;
                sumB += c & 0xFF;
            }
            for (int x = 0; x < len; x++) {
                int o = horizontal ? (l * w + x) : (x * w + l);
                out[o] = 0xFF000000 | ((sumR / div) << 16) | ((sumG / div) << 8) | (sumB / div);
                int add = clampi(x + r + 1, 0, len - 1);
                int rem = clampi(x - r, 0, len - 1);
                int a = in[horizontal ? (l * w + add) : (add * w + l)];
                int b = in[horizontal ? (l * w + rem) : (rem * w + l)];
                sumR += ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
                sumG += ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
                sumB += (a & 0xFF) - (b & 0xFF);
            }
        }
    }

    /** Scale so the longest side is at most maxSide. */
    public static Bitmap downscale(Bitmap src, int maxSide) {
        int w = src.getWidth(), h = src.getHeight();
        int longSide = Math.max(w, h);
        if (longSide <= maxSide) return src;
        float f = maxSide / (float) longSide;
        int nw = Math.max(1, Math.round(w * f));
        int nh = Math.max(1, Math.round(h * f));
        return Bitmap.createScaledBitmap(src, nw, nh, true);
    }
}
