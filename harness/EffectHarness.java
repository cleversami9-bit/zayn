import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import com.jasonsami.zayn.ImageEngine;
import com.jasonsami.zayn.Mesh;
import com.jasonsami.zayn.Params;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EffectHarness {

    private Mesh loadMesh(String path) throws Exception {
        float[] xs = new float[478], ys = new float[478];
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path)));
        String line;
        int i = 0;
        while ((line = r.readLine()) != null && i < 478) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\s+");
            xs[i] = Float.parseFloat(p[0]);
            ys[i] = Float.parseFloat(p[1]);
            i++;
        }
        r.close();
        return Mesh.of(xs, ys);
    }

    private float[] loadMask(String path, int w, int h) {
        Bitmap b = BitmapFactory.decodeFile(path);
        if (b == null) return null;
        Bitmap s = Bitmap.createScaledBitmap(b, w, h, true);
        float[] m = new float[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = s.getPixel(x, y);
                m[y * w + x] = ((c >> 16) & 0xFF) / 255f;
            }
        }
        return m;
    }

    private void save(Bitmap b, String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        FileOutputStream os = new FileOutputStream(f);
        b.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
    }

    private void saveCrop(Bitmap b, Rect r, String path) throws Exception {
        Rect c = new Rect(Math.max(0, r.left), Math.max(0, r.top),
                Math.min(b.getWidth(), r.right), Math.min(b.getHeight(), r.bottom));
        Bitmap out = Bitmap.createBitmap(c.width(), c.height(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawBitmap(b, c, new Rect(0, 0, c.width(), c.height()), new Paint(Paint.FILTER_BITMAP_FLAG));
        save(out, path);
    }

    private Rect faceRect(Mesh mesh, int w, int h) {
        float minX = 1, minY = 1, maxX = 0, maxY = 0;
        for (int i = 0; i < 478; i++) {
            minX = Math.min(minX, mesh.x[i]);
            maxX = Math.max(maxX, mesh.x[i]);
            minY = Math.min(minY, mesh.y[i]);
            maxY = Math.max(maxY, mesh.y[i]);
        }
        float pad = 0.14f;
        return new Rect((int) ((minX - pad) * w), (int) ((minY - pad) * h),
                (int) ((maxX + pad) * w), (int) ((maxY + pad) * h));
    }

    /** Zoomed eye strip and mouth strip, so the small effects are actually inspectable. */
    @Test
    public void zoomed() throws Exception {
        Bitmap src = BitmapFactory.decodeFile("/tmp/harness-photo.jpg");
        Mesh mesh = loadMesh("/tmp/shots/face-landmarks.txt");
        float[] mask = loadMask("/tmp/shots/face-mask.png", 240, 360);
        int w = src.getWidth(), h = src.getHeight();

        float eyeL = mesh.eyeCx(true) * w, eyeR = mesh.eyeCx(false) * w;
        float eyeY = mesh.eyeCy(true) * h;
        float ew = mesh.eyeW(true) * w;
        Rect eyes = new Rect((int) (eyeL - ew * 1.9f), (int) (eyeY - ew * 1.15f),
                (int) (eyeR + ew * 1.9f), (int) (eyeY + ew * 1.15f));
        Rect mouth = new Rect((int) ((mesh.mouthCx() - mesh.mouthW() * 0.75f) * w),
                (int) ((mesh.mouthCy() - mesh.mouthW() * 0.45f) * h),
                (int) ((mesh.mouthCx() + mesh.mouthW() * 0.75f) * w),
                (int) ((mesh.mouthCy() + mesh.mouthW() * 0.55f) * h));

        saveCrop(src, eyes, "/tmp/fx/z0-eyes-original.png");
        saveCrop(src, mouth, "/tmp/fx/z0-mouth-original.png");

        Params iris = new Params();
        iris.eyeColour = 1;
        iris.eyeColourAmt = 1f;
        saveCrop(ImageEngine.render(src, iris, true, mesh, mask, 240, 360), eyes, "/tmp/fx/z1-eyes-iris-blue.png");

        Params bright = new Params();
        bright.eyeBright = 0.9f;
        saveCrop(ImageEngine.render(src, bright, true, mesh, mask, 240, 360), eyes, "/tmp/fx/z2-eyes-bright.png");

        Params teeth = new Params();
        teeth.teeth = 1f;
        saveCrop(ImageEngine.render(src, teeth, true, mesh, mask, 240, 360), mouth, "/tmp/fx/z3-mouth-teeth.png");

        Params lips = new Params();
        lips.lips = 1f;
        lips.lipColour = 4;
        saveCrop(ImageEngine.render(src, lips, true, mesh, mask, 240, 360), mouth, "/tmp/fx/z4-mouth-lips-red.png");
        System.out.println("zoom done");
    }

    /** A spot is painted on, then healed by the brush, and both are saved from the same crop. */
    @Test
    public void blemishTest() throws Exception {
        Bitmap src = BitmapFactory.decodeFile("/tmp/blemish.jpg");
        Mesh mesh = loadMesh("/tmp/shots/face-landmarks.txt");
        float[] mask = loadMask("/tmp/shots/face-mask.png", 240, 360);
        int w = src.getWidth(), h = src.getHeight();
        Rect crop = new Rect(390, 620, 740, 800);
        saveCrop(src, crop, "/tmp/fx/b-before.png");

        Params p = new Params();
        p.blemish = 1f;
        p.strokes.add(new float[]{0f, 480f / w, 684f / h, 0.028f, 0f, 0f});
        p.strokes.add(new float[]{0f, 672f / w, 702f / h, 0.028f, 0f, 0f});
        p.strokes.add(new float[]{0f, 430f / w, 760f / h, 0.024f, 0f, 0f});
        Bitmap healed = ImageEngine.render(src, p, true, mesh, mask, 240, 360);
        saveCrop(healed, crop, "/tmp/fx/b-after.png");
        System.out.println("heal done");
    }

    @Test
    public void bodyEffects() throws Exception {
        Bitmap src = BitmapFactory.decodeFile("/tmp/body2.jpg");
        int w = src.getWidth(), h = src.getHeight();
        int mw = 200, mh = Math.round(200 * h / (float) w);
        float[] mask = loadMask("/tmp/shots/body-mask.png", mw, mh);
        Mesh empty = Mesh.of(new float[0], new float[0]);

        saveCrop(src, new Rect(0, 0, w, h), "/tmp/fx/b00-original.png");
        Params p1 = new Params();
        p1.waist = 1f;
        save(ImageEngine.render(src, p1, true, empty, mask, mw, mh), "/tmp/fx/b01-waist.png");
        Params p2 = new Params();
        p2.legs = 1f;
        save(ImageEngine.render(src, p2, true, empty, mask, mw, mh), "/tmp/fx/b02-legs.png");
        Params p3 = new Params();
        p3.bgBlur = 1f;
        save(ImageEngine.render(src, p3, true, empty, mask, mw, mh), "/tmp/fx/b03-bgblur.png");
        Params p4 = new Params();
        p4.bgCut = 1f;
        p4.bgFill = 1;
        save(ImageEngine.render(src, p4, true, empty, mask, mw, mh), "/tmp/fx/b04-cutout.png");
        System.out.println("body done");
    }
}
