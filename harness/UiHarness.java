import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.View;
import com.jasonsami.zayn.EditorScreen;
import com.jasonsami.zayn.ImageEngine;
import com.jasonsami.zayn.Mesh;
import com.jasonsami.zayn.Params;
import com.jasonsami.zayn.Preset;
import com.jasonsami.zayn.SliderView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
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
public class UiHarness {

    private static final int W = 1080;
    private static final int H = 2280;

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

    private void layout(EditorScreen s) {
        View root = s.getView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
    }

    private void shoot(EditorScreen s, String path) throws Exception {
        layout(s);
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        s.getView().draw(c);
        File f = new File(path);
        f.getParentFile().mkdirs();
        FileOutputStream os = new FileOutputStream(f);
        out.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("wrote " + path);
    }

    private void drag(SliderView v, float fraction) {
        int w = v.getWidth();
        int inset = (int) (9 * v.getResources().getDisplayMetrics().density);
        float x = inset + fraction * (w - 2 * inset);
        int y = v.getHeight() / 2;
        v.dispatchTouchEvent(android.view.MotionEvent.obtain(1, 1, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        v.dispatchTouchEvent(android.view.MotionEvent.obtain(1, 50, android.view.MotionEvent.ACTION_MOVE, x, y, 0));
        v.dispatchTouchEvent(android.view.MotionEvent.obtain(1, 90, android.view.MotionEvent.ACTION_UP, x, y, 0));
    }

    @Test
    public void ui() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Bitmap src = BitmapFactory.decodeFile("/tmp/harness-photo.jpg");
        Bitmap preview = ImageEngine.downscale(src, 1080);
        Mesh mesh = loadMesh("/tmp/shots/face-landmarks.txt");
        float[] mask = loadMask("/tmp/shots/face-mask.png", 240, 360);

        EditorScreen screen = new EditorScreen(ctx, new EditorScreen.Listener() {
            public void onRequestPick() { }
            public void onRequestSave() { }
            public void onRequestShare() { }
            public void onParamsChanged(boolean commit) { }
            public void onCropModeChanged(boolean c) { }
            public void onBrushModeChanged(int m) { }
        });
        screen.setOriginal(preview);
        screen.setPreview(preview);
        screen.setStatus("Face detected");

        Bitmap small = ImageEngine.downscale(preview, 132);
        Bitmap[] thumbs = new Bitmap[Preset.ALL.length];
        for (int i = 0; i < Preset.ALL.length; i++) {
            Params p = new Params();
            Preset.ALL[i].applyTo(p);
            p.preset = i;
            thumbs[i] = ImageEngine.render(small, p);
        }
        screen.setThumbs(thumbs);

        // Face tab, with real mesh-driven edits applied through the sliders
        screen.showPanel(EditorScreen.TAB_FACE_INDEX);
        layout(screen);
        drag(screen.sliderFor(EditorScreen.FIELD_FACE_SLIM), 0.75f);
        drag(screen.sliderFor(EditorScreen.FIELD_EYE_SIZE), 0.6f);
        drag(screen.sliderFor(EditorScreen.FIELD_TEETH), 0.85f);
        drag(screen.sliderFor(EditorScreen.FIELD_BLUSH), 0.55f);
        System.out.println("face params slim=" + screen.params.faceSlim + " eyes=" + screen.params.eyeSize
                + " teeth=" + screen.params.teeth + " blush=" + screen.params.blush);
        screen.setPreview(ImageEngine.render(preview, screen.params.copy(), true, mesh, mask, 240, 360));
        shoot(screen, "/tmp/shots/ui-face.png");

        // Body tab
        screen.showPanel(EditorScreen.TAB_BODY_INDEX);
        layout(screen);
        drag(screen.sliderFor(EditorScreen.FIELD_BG_BLUR), 0.7f);
        screen.setPreview(ImageEngine.render(preview, screen.params.copy(), true, mesh, mask, 240, 360));
        shoot(screen, "/tmp/shots/ui-body.png");
    }
}
