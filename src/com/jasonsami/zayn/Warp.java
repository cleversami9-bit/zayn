package com.jasonsami.zayn;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Local reshaping: an inverse-mapped set of elliptical scale and drag operations, sampled
 * bilinearly. Everything is expressed in normalised image coordinates so the same warp works
 * on the preview and on the full-resolution export.
 */
public final class Warp {

    public static final int SCALE = 0, DRAG = 1;

    public static final class Op {
        public float cx, cy, rx, ry;
        public int type;
        public float sx, sy;   // scale: positive compresses toward the centre, negative expands
        public float dx, dy;   // drag offset, normalised
    }

    private final List<Op> ops = new ArrayList<Op>();

    public boolean isEmpty() {
        return ops.isEmpty();
    }

    public void clear() {
        ops.clear();
    }

    public void scale(float cx, float cy, float rx, float ry, float sx, float sy) {
        if (Math.abs(sx) < 0.0005f && Math.abs(sy) < 0.0005f) return;
        Op o = new Op();
        o.type = SCALE;
        o.cx = cx; o.cy = cy; o.rx = Math.max(rx, 0.01f); o.ry = Math.max(ry, 0.01f);
        o.sx = sx; o.sy = sy;
        ops.add(o);
    }

    public void drag(float cx, float cy, float rx, float ry, float dx, float dy) {
        Op o = new Op();
        o.type = DRAG;
        o.cx = cx; o.cy = cy; o.rx = Math.max(rx, 0.01f); o.ry = Math.max(ry, 0.01f);
        o.dx = dx; o.dy = dy;
        ops.add(o);
    }

    public int size() {
        return ops.size();
    }

    public Bitmap apply(Bitmap src) {
        if (ops.isEmpty()) return src;
        int w = src.getWidth(), h = src.getHeight();
        int[] in = new int[w * h];
        src.getPixels(in, 0, w, 0, 0, w, h);
        int[] out = new int[w * h];
        float[] ax = new float[1];
        for (int y = 0; y < h; y++) {
            float ny = y / (float) h;
            for (int x = 0; x < w; x++) {
                float nx = x / (float) w;
                float px = nx, py = ny;
                for (int i = 0; i < ops.size(); i++) {
                    Op o = ops.get(i);
                    float ux = (px - o.cx) / o.rx;
                    float uy = (py - o.cy) / o.ry;
                    float d = (float) Math.sqrt(ux * ux + uy * uy);
                    if (d >= 1f) continue;
                    float wgt = 1f - d;
                    wgt = wgt * wgt * (3f - 2f * wgt);
                    if (o.type == SCALE) {
                        px = o.cx + (px - o.cx) * (1f + o.sx * wgt);
                        py = o.cy + (py - o.cy) * (1f + o.sy * wgt);
                    } else {
                        px -= o.dx * wgt;
                        py -= o.dy * wgt;
                    }
                }
                out[y * w + x] = sample(in, w, h, px, py);
            }
        }
        Bitmap res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        res.setPixels(out, 0, w, 0, 0, w, h);
        return res;
    }

    private static int sample(int[] in, int w, int h, float nx, float ny) {
        float fx = nx * w - 0.5f;
        float fy = ny * h - 0.5f;
        int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy);
        float tx = fx - x0, ty = fy - y0;
        int x1 = x0 + 1, y1 = y0 + 1;
        x0 = clampI(x0, 0, w - 1); x1 = clampI(x1, 0, w - 1);
        y0 = clampI(y0, 0, h - 1); y1 = clampI(y1, 0, h - 1);
        int c00 = in[y0 * w + x0], c10 = in[y0 * w + x1];
        int c01 = in[y1 * w + x0], c11 = in[y1 * w + x1];
        int r = mix(mix((c00 >> 16) & 0xFF, (c10 >> 16) & 0xFF, tx),
                mix((c01 >> 16) & 0xFF, (c11 >> 16) & 0xFF, tx), ty);
        int g = mix(mix((c00 >> 8) & 0xFF, (c10 >> 8) & 0xFF, tx),
                mix((c01 >> 8) & 0xFF, (c11 >> 8) & 0xFF, tx), ty);
        int b = mix(mix(c00 & 0xFF, c10 & 0xFF, tx), mix(c01 & 0xFF, c11 & 0xFF, tx), ty);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    private static int clampI(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
