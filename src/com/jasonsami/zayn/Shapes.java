package com.jasonsami.zayn;

import java.util.List;

/**
 * Turns the mesh and the person mask into actual reshaping: face contour, eyes, nose, chin,
 * forehead, and the waist and legs found from the silhouette.
 */
public final class Shapes {

    /** Where the body is, read off the segmentation mask. */
    public static final class Body {
        public boolean ok;
        public float cx;
        public float waistY, waistW;
        public float hipY, footY;
    }

    private Shapes() {}

    public static Body body(float[] mask, int mw, int mh) {
        Body b = new Body();
        if (mask == null || mw < 4 || mh < 4) return b;
        float[] span = new float[mh];
        float[] minx = new float[mh];
        float[] maxx = new float[mh];
        int top = -1, bottom = -1;
        float widest = 0f;
        for (int y = 0; y < mh; y++) {
            int first = -1, last = -1;
            for (int x = 0; x < mw; x++) {
                if (mask[y * mw + x] > 0.5f) {
                    if (first < 0) first = x;
                    last = x;
                }
            }
            if (first >= 0) {
                span[y] = (last - first) / (float) mw;
                minx[y] = first / (float) mw;
                maxx[y] = last / (float) mw;
                if (top < 0) top = y;
                bottom = y;
                if (span[y] > widest) widest = span[y];
            }
        }
        if (top < 0 || bottom <= top || widest < 0.05f) return b;
        int from = top + Math.round((bottom - top) * 0.30f);
        int to = top + Math.round((bottom - top) * 0.68f);
        int waist = from;
        float narrowest = Float.MAX_VALUE;
        for (int y = from; y <= to && y < mh; y++) {
            if (span[y] > 0.02f && span[y] < narrowest) {
                narrowest = span[y];
                waist = y;
            }
        }
        int hip = Math.min(mh - 1, waist + Math.round((bottom - waist) * 0.22f));
        b.ok = true;
        b.waistY = waist / (float) mh;
        b.waistW = narrowest;
        b.cx = (minx[waist] + maxx[waist]) / 2f;
        b.hipY = hip / (float) mh;
        b.footY = bottom / (float) mh;
        return b;
    }

    public static void build(Warp w, Mesh m, Params p, float[] mask, int mw, int mh) {
        if (m != null && m.ok) {
            float fw = m.faceW(), fh = m.faceH();
            if (p.faceSlim > 0.001f) {
                float k = p.faceSlim * 0.34f;
                int[] lp = {172, 132, 58};
                int[] rp = {397, 361, 288};
                for (int i = 0; i < lp.length; i++) {
                    w.scale(m.x[lp[i]], m.y[lp[i]], fw * 0.26f, fh * 0.10f, k, 0f);
                    w.scale(m.x[rp[i]], m.y[rp[i]], fw * 0.26f, fh * 0.10f, k, 0f);
                }
            }
            if (p.eyeSize > 0.001f) {
                for (int s = 0; s < 2; s++) {
                    boolean left = s == 0;
                    float ew = m.eyeW(left);
                    w.scale(m.eyeCx(left), m.eyeCy(left), ew * 0.62f, ew * 0.52f,
                            -p.eyeSize * 0.26f, -p.eyeSize * 0.26f);
                }
            }
            if (Math.abs(p.noseWidth) > 0.001f) {
                w.scale(m.x[1], m.y[1], fw * 0.19f, fh * 0.09f, p.noseWidth * 0.28f, 0f);
            }
            if (Math.abs(p.chin) > 0.001f) {
                w.scale(m.x[152], m.y[152] - fh * 0.02f, fw * 0.28f, fh * 0.09f, 0f, p.chin * 0.32f);
            }
            if (Math.abs(p.forehead) > 0.001f) {
                w.scale(m.x[10], m.y[10] + fh * 0.02f, fw * 0.36f, fh * 0.09f, 0f, p.forehead * 0.30f);
            }
        }

        if (mask != null && (p.waist > 0.001f || p.legs > 0.001f)) {
            Body b = body(mask, mw, mh);
            if (b.ok) {
                if (p.waist > 0.001f) {
                    float ry = Math.max(0.04f, (b.hipY - b.waistY) * 0.85f);
                    w.scale(b.cx, b.waistY, Math.max(0.12f, b.waistW * 0.85f), ry,
                            p.waist * 0.20f, 0f);
                }
                if (p.legs > 0.001f) {
                    float top = b.hipY, bottom = b.footY;
                    if (bottom > top + 0.05f) {
                        w.scale(b.cx, (top + bottom) / 2f, 0.42f, (bottom - top) / 2f,
                                0f, -p.legs * 0.16f);
                    }
                }
            }
        }

        List<float[]> strokes = p.strokes;
        if (strokes != null) {
            for (float[] s : strokes) {
                if (s[0] != 1f) continue;
                w.drag(s[1], s[2], Math.max(0.02f, s[3]), Math.max(0.02f, s[3]), s[4], s[5]);
            }
        }
    }
}
