package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;

import java.util.List;

/**
 * The 478-point face mesh from MediaPipe's FaceLandmarker, bundled as an asset.
 * All coordinates are normalised to the image, 0..1.
 */
public final class Mesh {
    public static final int N = 478;

    public boolean ok;
    public final float[] x = new float[N];
    public final float[] y = new float[N];

    private static FaceLandmarker landmarker;

    public static Mesh of(float[] xs, float[] ys) {
        Mesh m = new Mesh();
        int n = Math.min(N, Math.min(xs.length, ys.length));
        if (n < 100) return m;
        System.arraycopy(xs, 0, m.x, 0, n);
        System.arraycopy(ys, 0, m.y, 0, n);
        m.ok = true;
        return m;
    }

    public static synchronized Mesh detect(Context ctx, Bitmap bmp) {
        Mesh m = new Mesh();
        try {
            if (landmarker == null) {
                BaseOptions base = BaseOptions.builder()
                        .setModelAssetPath("face_landmarker.task")
                        .build();
                FaceLandmarker.FaceLandmarkerOptions opts = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(base)
                        .setRunningMode(RunningMode.IMAGE)
                        .setNumFaces(1)
                        .setMinFaceDetectionConfidence(0.4f)
                        .setMinFacePresenceConfidence(0.4f)
                        .setMinTrackingConfidence(0.4f)
                        .build();
                landmarker = FaceLandmarker.createFromOptions(ctx, opts);
            }
            MPImage img = new BitmapImageBuilder(bmp).build();
            FaceLandmarkerResult r = landmarker.detect(img);
            List<List<NormalizedLandmark>> faces = r.faceLandmarks();
            if (faces.isEmpty()) return m;
            List<NormalizedLandmark> pts = faces.get(0);
            int n = Math.min(N, pts.size());
            for (int i = 0; i < n; i++) {
                m.x[i] = pts.get(i).x();
                m.y[i] = pts.get(i).y();
            }
            m.ok = n > 100;
        } catch (Throwable t) {
            m.ok = false;
        }
        return m;
    }

    public float midX(int a, int b) { return (x[a] + x[b]) / 2f; }

    public float midY(int a, int b) { return (y[a] + y[b]) / 2f; }

    public float faceW() { return Math.abs(x[454] - x[234]); }

    public float faceH() { return Math.abs(y[152] - y[10]); }

    public float faceCx() { return (x[234] + x[454]) / 2f; }

    public float eyeW(boolean left) { return Math.abs(left ? x[133] - x[33] : x[263] - x[362]); }

    public float eyeCx(boolean left) { return left ? midX(33, 133) : midX(362, 263); }

    public float eyeCy(boolean left) { return left ? midY(159, 145) : midY(386, 374); }

    public float mouthW() { return Math.abs(x[291] - x[61]); }

    public float mouthCx() { return midX(61, 291); }

    public float mouthCy() { return midY(13, 14); }
}
