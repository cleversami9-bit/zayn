package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.ByteBufferExtractor;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter;
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenterResult;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;

/** Person-versus-background mask from MediaPipe's selfie segmenter, 0..1 per pixel. */
public final class Segment {
    private static ImageSegmenter segmenter;

    private Segment() {}

    public static synchronized float[] mask(Context ctx, Bitmap bmp, int outW, int outH) {
        try {
            if (segmenter == null) {
                BaseOptions base = BaseOptions.builder()
                        .setModelAssetPath("selfie_segmenter.tflite")
                        .build();
                ImageSegmenter.ImageSegmenterOptions opts = ImageSegmenter.ImageSegmenterOptions.builder()
                        .setBaseOptions(base)
                        .setRunningMode(RunningMode.IMAGE)
                        .setOutputCategoryMask(false)
                        .setOutputConfidenceMasks(true)
                        .build();
                segmenter = ImageSegmenter.createFromOptions(ctx, opts);
            }
            MPImage img = new BitmapImageBuilder(bmp).build();
            ImageSegmenterResult r = segmenter.segment(img);
            Optional<List<MPImage>> conf = r.confidenceMasks();
            if (!conf.isPresent() || conf.get().isEmpty()) return null;
            MPImage m = conf.get().get(0);
            int mw = m.getWidth(), mh = m.getHeight();
            ByteBuffer buf = ByteBufferExtractor.extract(m);
            if (buf == null) return null;
            float[] out = new float[outW * outH];
            boolean asFloat = buf.capacity() >= mw * mh * 4;
            for (int yy = 0; yy < outH; yy++) {
                int sy = Math.min(mh - 1, yy * mh / outH);
                for (int xx = 0; xx < outW; xx++) {
                    int sx = Math.min(mw - 1, xx * mw / outW);
                    int idx = sy * mw + sx;
                    float v = asFloat ? buf.getFloat(idx * 4) : (buf.get(idx) & 0xFF) / 255f;
                    out[yy * outW + xx] = v < 0f ? 0f : (v > 1f ? 1f : v);
                }
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}
