package com.jasonsami.zayn;

/**
 * The pixel-level beauty work: teeth, eyes, iris colour, lips, blush, eye shadow,
 * blemish healing and the background pass. Regions come from the mesh contours or from the
 * segmentation mask, so an effect only touches where the model says the feature is.
 */
public final class FaceFx {

    public static final String[] EYE_COLOURS = {"Hazel", "Blue", "Green", "Grey", "Amber", "Violet"};
    private static final int[][] EYE_RGB = {
            {140, 96, 52}, {70, 120, 196}, {74, 130, 92}, {120, 128, 134}, {190, 138, 52}, {126, 96, 158}};

    public static final String[] LIP_COLOURS = {"Rose", "Coral", "Berry", "Nude", "Red"};
    private static final int[][] LIP_RGB = {
            {186, 84, 104}, {206, 96, 84}, {140, 52, 74}, {178, 124, 108}, {172, 42, 52}};

    public static final String[] BLUSH_COLOURS = {"Rose", "Peach", "Berry"};
    private static final int[][] BLUSH_RGB = {{226, 126, 140}, {232, 150, 120}, {214, 108, 126}};

    public static final String[] SHADOW_COLOURS = {"Taupe", "Plum", "Bronze"};
    private static final int[][] SHADOW_RGB = {{118, 82, 78}, {96, 74, 92}, {128, 100, 72}};

    /** MediaPipe lip contours. */
    private static final int[] LIPS_OUTER = {61, 185, 40, 39, 37, 0, 267, 269, 270, 409, 291,
            375, 321, 405, 314, 17, 84, 181, 91, 146};
    private static final int[] LIPS_INNER = {78, 191, 80, 81, 82, 13, 312, 311, 310, 415, 308,
            324, 318, 402, 317, 14, 87, 178, 88, 95};

    private FaceFx() {}

    // ---- helpers ---------------------------------------------------------

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static float smooth(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        return t * t * (3f - 2f * t);
    }

    private static float luma(int c) {
        return 0.299f * ((c >> 16) & 0xFF) + 0.587f * ((c >> 8) & 0xFF) + 0.114f * (c & 0xFF);
    }

    private static int mix(int c, int tr, int tg, int tb, float k) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        r = clamp(Math.round(r + (tr - r) * k));
        g = clamp(Math.round(g + (tg - g) * k));
        b = clamp(Math.round(b + (tb - b) * k));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static float ellipse(float nx, float ny, float cx, float cy, float rx, float ry, float soft) {
        float ux = (nx - cx) / Math.max(rx, 1e-4f);
        float uy = (ny - cy) / Math.max(ry, 1e-4f);
        float d = (float) Math.sqrt(ux * ux + uy * uy);
        if (d >= 1f) return 0f;
        float t = (1f - d) / Math.max(soft, 1e-3f);
        return smooth(t > 1f ? 1f : t);
    }

    /** Scanline fill of a landmark polygon into a 0..1 coverage map. */
    private static float[] polyMask(Mesh m, int[] idx, int w, int h) {
        float[] out = new float[w * h];
        int n = idx.length;
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = m.x[idx[i]] * w;
            ys[i] = m.y[idx[i]] * h;
        }
        int minY = h, maxY = 0;
        for (int i = 0; i < n; i++) {
            minY = (int) Math.min(minY, Math.floor(ys[i]));
            maxY = (int) Math.max(maxY, Math.ceil(ys[i]));
        }
        minY = Math.max(0, minY);
        maxY = Math.min(h - 1, maxY);
        float[] cross = new float[n];
        for (int y = minY; y <= maxY; y++) {
            float sy = y + 0.5f;
            int cn = 0;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float y0 = ys[i], y1 = ys[j];
                if ((y0 <= sy && y1 > sy) || (y1 <= sy && y0 > sy)) {
                    float t = (sy - y0) / (y1 - y0);
                    cross[cn++] = xs[i] + t * (xs[j] - xs[i]);
                }
            }
            for (int a = 0; a < cn - 1; a++) {
                for (int b = a + 1; b < cn; b++) {
                    if (cross[b] < cross[a]) {
                        float tmp = cross[a];
                        cross[a] = cross[b];
                        cross[b] = tmp;
                    }
                }
            }
            for (int a = 0; a + 1 < cn; a += 2) {
                int x0 = Math.max(0, (int) Math.ceil(cross[a] - 0.5f));
                int x1 = Math.min(w - 1, (int) Math.floor(cross[a + 1] - 0.5f));
                for (int x = x0; x <= x1; x++) out[y * w + x] = 1f;
            }
        }
        return feather(out, w, h, 2);
    }

    private static float[] feather(float[] mask, int w, int h, int r) {
        float[] tmp = new float[mask.length];
        float[] out = new float[mask.length];
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            float sum = 0;
            for (int k = -r; k <= r; k++) sum += mask[y * w + clampI(k, 0, w - 1)];
            for (int x = 0; x < w; x++) {
                tmp[y * w + x] = sum / div;
                sum += mask[y * w + clampI(x + r + 1, 0, w - 1)] - mask[y * w + clampI(x - r, 0, w - 1)];
            }
        }
        for (int x = 0; x < w; x++) {
            float sum = 0;
            for (int k = -r; k <= r; k++) sum += tmp[clampI(k, 0, h - 1) * w + x];
            for (int y = 0; y < h; y++) {
                out[y * w + x] = sum / div;
                sum += tmp[clampI(y + r + 1, 0, h - 1) * w + x] - tmp[clampI(y - r, 0, h - 1) * w + x];
            }
        }
        return out;
    }

    private static int clampI(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ---- teeth -----------------------------------------------------------

    public static void teeth(int[] px, int w, int h, Mesh m, float k) {
        if (!m.ok || k <= 0.001f) return;
        float[] inner = polyMask(m, LIPS_INNER, w, h);
        for (int i = 0; i < px.length; i++) {
            float a = inner[i];
            if (a <= 0.01f) continue;
            int c = px[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
            float sat = mx == 0 ? 0f : (mx - mn) / (float) mx;
            float l = luma(c);
            if (l < 80f || sat > 0.5f) continue;
            float wgt = k * a * smooth((l - 80f) / 70f);
            px[i] = mix(c, 238, 238, 236, wgt * 0.65f);
        }
    }

    // ---- eyes ------------------------------------------------------------

    private static float[] eyeBox(Mesh m, boolean left, int w, int h) {
        float cx = m.eyeCx(left) * w, cy = m.eyeCy(left) * h;
        float ew = m.eyeW(left) * w;
        float openH = Math.abs(m.y[159] - m.y[145]) * h;
        return new float[]{cx, cy, ew, openH};
    }

    public static void eyeBright(int[] px, int w, int h, Mesh m, float k) {
        if (!m.ok || k <= 0.001f) return;
        for (int side = 0; side < 2; side++) {
            float[] b = eyeBox(m, side == 0, w, h);
            float cx = b[0], cy = b[1], ew = b[2], openH = Math.max(b[3], ew * 0.10f);
            int x0 = Math.max(0, (int) (cx - ew * 0.62f)), x1 = Math.min(w - 1, (int) (cx + ew * 0.62f));
            int y0 = Math.max(0, (int) (cy - openH * 0.85f)), y1 = Math.min(h - 1, (int) (cy + openH * 0.85f));
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float a = ellipse(x / (float) w, y / (float) h, cx / w, cy / h,
                            ew * 0.60f / w, openH * 0.8f / h, 0.7f);
                    if (a <= 0f) continue;
                    int c = px[y * w + x];
                    float l = luma(c);
                    float wgt = k * a * (0.30f + 0.70f * smooth(l / 110f));
                    int r = clamp(Math.round(((c >> 16) & 0xFF) * (1f + wgt * 0.22f) + wgt * 18f));
                    int g = clamp(Math.round(((c >> 8) & 0xFF) * (1f + wgt * 0.22f) + wgt * 20f));
                    int bb = clamp(Math.round((c & 0xFF) * (1f + wgt * 0.20f) + wgt * 22f));
                    px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | bb;
                }
            }
        }
    }

    /**
     * Iris recolour. Skipped on an eye that is not open enough to have a visible iris, and
     * limited to pixels darker than the eye's own average, so the lid and sclera are untouched.
     * The pupil and the specular highlight are protected, which is what makes it read as a lens.
     */
    public static void eyeColour(int[] px, int w, int h, Mesh m, float k, int colour) {
        if (!m.ok || k <= 0.001f) return;
        int idx = Math.max(0, Math.min(EYE_RGB.length - 1, colour));
        int tr = EYE_RGB[idx][0], tg = EYE_RGB[idx][1], tb = EYE_RGB[idx][2];
        for (int side = 0; side < 2; side++) {
            float[] b = eyeBox(m, side == 0, w, h);
            float cx = b[0], cy = b[1], ew = b[2], openH = b[3];
            if (openH < ew * 0.17f) continue;
            float R = Math.max(3f, ew * 0.36f);
            int x0 = Math.max(0, (int) (cx - R)), x1 = Math.min(w - 1, (int) (cx + R));
            int y0 = Math.max(0, (int) (cy - Math.min(R, openH * 0.9f)));
            int y1 = Math.min(h - 1, (int) (cy + Math.min(R, openH * 0.9f)));
            float sum = 0;
            int n = 0;
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    sum += luma(px[y * w + x]);
                    n++;
                }
            }
            if (n == 0) continue;
            float mean = sum / n;
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float dx = x - cx, dy = y - cy;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d >= R) continue;
                    int c = px[y * w + x];
                    float l = luma(c);
                    if (l > mean * 1.02f) continue;          // sclera and skin stay as they are
                    float a = smooth((R - d) / (R * 0.5f));
                    float protectDark = smooth((l - 26f) / 30f);   // pupil
                    float protectLight = 1f - smooth((l - 222f) / 26f); // highlight
                    float wgt = k * a * protectDark * protectLight;
                    if (wgt <= 0.002f) continue;
                    float shade = 0.72f + 0.80f * (l / 255f);
                    px[y * w + x] = mix(c, clamp(Math.round(tr * shade)),
                            clamp(Math.round(tg * shade)), clamp(Math.round(tb * shade)), wgt);
                }
            }
        }
    }

    // ---- makeup ----------------------------------------------------------

    public static void lips(int[] px, int w, int h, Mesh m, float k, int colour) {
        if (!m.ok || k <= 0.001f) return;
        int idx = Math.max(0, Math.min(LIP_RGB.length - 1, colour));
        int tr = LIP_RGB[idx][0], tg = LIP_RGB[idx][1], tb = LIP_RGB[idx][2];
        float[] outer = polyMask(m, LIPS_OUTER, w, h);
        float[] inner = polyMask(m, LIPS_INNER, w, h);
        for (int i = 0; i < px.length; i++) {
            float a = outer[i] * (1f - inner[i]);
            if (a <= 0.01f) continue;
            int c = px[i];
            float l = luma(c);
            float shade = 0.42f + 0.95f * (l / 190f);
            px[i] = mix(c, clamp(Math.round(tr * shade)), clamp(Math.round(tg * shade)),
                    clamp(Math.round(tb * shade)), k * a * 0.78f);
        }
    }

    public static void blush(int[] px, int w, int h, Mesh m, float k, int colour) {
        if (!m.ok || k <= 0.001f) return;
        int idx = Math.max(0, Math.min(BLUSH_RGB.length - 1, colour));
        int tr = BLUSH_RGB[idx][0], tg = BLUSH_RGB[idx][1], tb = BLUSH_RGB[idx][2];
        float fw = m.faceW(), fh = m.faceH();
        for (int side = 0; side < 2; side++) {
            float cx = side == 0 ? m.x[205] : m.x[425];
            float cy = (side == 0 ? m.y[205] : m.y[425]) + fh * 0.05f;
            float rx = fw * 0.24f, ry = fh * 0.12f;
            for (int y = 0; y < h; y++) {
                float ny = y / (float) h;
                if (ny < cy - ry || ny > cy + ry) continue;
                for (int x = 0; x < w; x++) {
                    float a = ellipse(x / (float) w, ny, cx, cy, rx, ry, 1f);
                    if (a <= 0f) continue;
                    int c = px[y * w + x];
                    px[y * w + x] = mix(c, tr, tg, tb, k * a * 0.32f);
                }
            }
        }
    }

    public static void eyeShadow(int[] px, int w, int h, Mesh m, float k, int colour) {
        if (!m.ok || k <= 0.001f) return;
        int idx = Math.max(0, Math.min(SHADOW_RGB.length - 1, colour));
        int tr = SHADOW_RGB[idx][0], tg = SHADOW_RGB[idx][1], tb = SHADOW_RGB[idx][2];
        for (int side = 0; side < 2; side++) {
            boolean left = side == 0;
            float cx = m.eyeCx(left);
            float cy = m.eyeCy(left) - m.eyeW(left) * 0.42f;
            float rx = m.eyeW(left) * 0.92f, ry = m.eyeW(left) * 0.42f;
            for (int y = 0; y < h; y++) {
                float ny = y / (float) h;
                if (ny < cy - ry || ny > cy + ry) continue;
                for (int x = 0; x < w; x++) {
                    float a = ellipse(x / (float) w, ny, cx, cy, rx, ry, 0.9f);
                    if (a <= 0f) continue;
                    int c = px[y * w + x];
                    px[y * w + x] = mix(c, tr, tg, tb, k * a * 0.28f);
                }
            }
        }
    }

    // ---- blemish heal ----------------------------------------------------

    /**
     * Spot heal. Inside the brush the pixel is pulled toward skin sampled on a ring outside the
     * spot, weighted by how far the pixel strays from that skin, so a spot goes and texture stays.
     */
    public static void blemish(int[] px, int w, int h, java.util.List<float[]> strokes, float k) {
        if (strokes == null || strokes.isEmpty() || k <= 0.001f) return;
        int[] src = px.clone();
        for (float[] s : strokes) {
            if (s[0] != 0f) continue;
            float cx = s[1] * w, cy = s[2] * h;
            float r = Math.max(4f, s[3] * Math.min(w, h));
            float ring = Math.max(3f, r * 0.95f);
            int x0 = Math.max(0, (int) (cx - r)), x1 = Math.min(w - 1, (int) (cx + r));
            int y0 = Math.max(0, (int) (cy - r)), y1 = Math.min(h - 1, (int) (cy + r));
            int[] rr = new int[8], gg = new int[8], bb = new int[8];
            for (int a = 0; a < 8; a++) {
                double th = a * Math.PI / 4.0;
                int sx = clampI((int) (cx + Math.cos(th) * ring), 0, w - 1);
                int sy = clampI((int) (cy + Math.sin(th) * ring), 0, h - 1);
                int c = src[sy * w + sx];
                rr[a] = (c >> 16) & 0xFF;
                gg[a] = (c >> 8) & 0xFF;
                bb[a] = c & 0xFF;
            }
            java.util.Arrays.sort(rr);
            java.util.Arrays.sort(gg);
            java.util.Arrays.sort(bb);
            int mr = (rr[3] + rr[4]) / 2, mg = (gg[3] + gg[4]) / 2, mb = (bb[3] + bb[4]) / 2;
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float dx = x - cx, dy = y - cy;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d >= r) continue;
                    float a = smooth((r - d) / (r * 0.75f));
                    int c = px[y * w + x];
                    int r0 = (c >> 16) & 0xFF, g0 = (c >> 8) & 0xFF, b0 = c & 0xFF;
                    float diff = (Math.abs(r0 - mr) + Math.abs(g0 - mg) + Math.abs(b0 - mb)) / 3f;
                    float wgt = k * a * smooth(diff / 12f);
                    px[y * w + x] = mix(c, mr, mg, mb, wgt);
                }
            }
        }
    }

    // ---- background ------------------------------------------------------

    /** Real cut-out: the segmentation mask decides what is background, then blur or fill it. */
    public static void background(int[] px, int w, int h, float[] mask, int mw, int mh,
                                  float blurK, float cutK, int fillR, int fillG, int fillB) {
        if (mask == null) return;
        if (blurK <= 0.001f && cutK <= 0.001f) return;
        int[] soft = blurK > 0.001f ? ImageEngine.boxBlur(px, w, h, Math.max(2, Math.round(7 * blurK))) : null;
        for (int y = 0; y < h; y++) {
            int my = Math.min(mh - 1, y * mh / h);
            for (int x = 0; x < w; x++) {
                int mx = Math.min(mw - 1, x * mw / w);
                float person = mask[my * mw + mx];
                float bg = 1f - smooth(person * 1.25f);
                if (bg <= 0.002f) continue;
                int c = px[y * w + x];
                if (soft != null && blurK > 0.001f) {
                    int s = soft[y * w + x];
                    c = mix(c, (s >> 16) & 0xFF, (s >> 8) & 0xFF, s & 0xFF, bg * blurK);
                }
                if (cutK > 0.001f) c = mix(c, fillR, fillG, fillB, bg * cutK);
                px[y * w + x] = c;
            }
        }
    }
}
