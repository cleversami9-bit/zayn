package com.jasonsami.zayn;

import android.graphics.Bitmap;
import android.graphics.PointF;
import android.media.FaceDetector;

/**
 * Where the face is, in normalised image coordinates (0..1).
 *
 * android.media.FaceDetector gives a face midpoint and an eye separation and nothing else,
 * so the eye points, mouth, chin and forehead are derived from those two numbers with the
 * usual proportions. Everything downstream is a heuristic anchored on a real detection.
 */
public final class FaceInfo {
    public boolean found;
    public float cx, cy;
    public float eyeDist;
    public float eyeLx, eyeLy, eyeRx, eyeRy;
    public float mouthX, mouthY;
    public float chinY, browY;
    public float halfW, top;

    public static FaceInfo detect(Bitmap src) {
        FaceInfo f = new FaceInfo();
        if (src == null) return f;
        int w = src.getWidth(), h = src.getHeight();
        int probe = 640;
        float scale = Math.min(1f, probe / (float) Math.max(w, h));
        Bitmap small = Bitmap.createScaledBitmap(src, Math.max(1, Math.round(w * scale)),
                Math.max(1, Math.round(h * scale)), true);
        Bitmap rgb = small.getConfig() == Bitmap.Config.RGB_565 ? small
                : small.copy(Bitmap.Config.RGB_565, false);
        FaceDetector fd = new FaceDetector(rgb.getWidth(), rgb.getHeight(), 1);
        FaceDetector.Face[] faces = new FaceDetector.Face[1];
        int n = 0;
        try {
            n = fd.findFaces(rgb, faces);
        } catch (Exception e) {
            n = 0;
        }
        if (n > 0 && faces[0] != null) {
            PointF mid = new PointF();
            faces[0].getMidPoint(mid);
            float eyes = faces[0].eyesDistance();
            float nx = mid.x / rgb.getWidth();
            float ny = mid.y / rgb.getHeight();
            float ne = eyes / (float) rgb.getWidth();
            // normalise the eye separation against the image height so radii behave on any crop
            float aspect = w / (float) h;
            f.found = true;
            f.cx = nx;
            f.cy = ny;
            f.eyeDist = ne;
            f.eyeLx = nx - ne;
            f.eyeRx = nx + ne;
            f.eyeLy = ny;
            f.eyeRy = ny;
            f.mouthX = nx;
            f.mouthY = ny + 0.80f * ne * aspect;
            f.chinY = ny + 1.55f * ne * aspect;
            f.browY = ny - 0.55f * ne * aspect;
            f.halfW = 1.75f * ne;
            f.top = ny - 1.25f * ne * aspect;
        }
        if (rgb != small) rgb.recycle();
        if (small != src) small.recycle();
        return f;
    }
}
