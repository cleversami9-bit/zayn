import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.MotionEvent;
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

/** Clean 1080-wide captures of the three tabs that go on the site. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UiShots {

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
        FileOutputStream os = new FileOutputStream(new File(path));
        out.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("wrote " + path + " " + out.getWidth() + "x" + out.getHeight());
    }

    private void drag(SliderView v, float fraction) {
        int w = v.getWidth();
        int inset = (int) (9 * v.getResources().getDisplayMetrics().density);
        float x = inset + fraction * (w - 2 * inset);
        int y = v.getHeight() / 2;
        v.dispatchTouchEvent(MotionEvent.obtain(1, 1, MotionEvent.ACTION_DOWN, x, y, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(1, 50, MotionEvent.ACTION_MOVE, x, y, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(1, 90, MotionEvent.ACTION_UP, x, y, 0));
    }

    private EditorScreen screen(Context ctx) {
        return new EditorScreen(ctx, new EditorScreen.Listener() {
            public void onRequestPick() { }
            public void onRequestSave() { }
            public void onRequestShare() { }
            public void onParamsChanged(boolean commit) { }
            public void onCropModeChanged(boolean c) { }
            public void onBrushModeChanged(int m) { }
        });
    }

    private void thumbs(EditorScreen s, Bitmap preview) {
        Bitmap small = ImageEngine.downscale(preview, 132);
        Bitmap[] t = new Bitmap[Preset.ALL.length];
        for (int i = 0; i < Preset.ALL.length; i++) {
            Params p = new Params();
            Preset.ALL[i].applyTo(p);
            p.preset = i;
            t[i] = ImageEngine.render(small, p);
        }
        s.setThumbs(t);
    }

    @Test
    public void shots() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();

        // FACE
        Bitmap portrait = BitmapFactory.decodeFile("/tmp/harness-photo.jpg");
        Bitmap pv = ImageEngine.downscale(portrait, 1080);
        Mesh mesh = loadMesh("/tmp/shots/face-landmarks.txt");
        float[] mask = loadMask("/tmp/shots/face-mask.png", 240, 360);
        EditorScreen face = screen(ctx);
        face.setOriginal(pv);
        face.setPreview(pv);
        thumbs(face, pv);
        face.setStatus("Face detected");
        face.showPanel(EditorScreen.TAB_FACE_INDEX);
        layout(face);
        drag(face.sliderFor(EditorScreen.FIELD_FACE_SLIM), 0.62f);
        drag(face.sliderFor(EditorScreen.FIELD_EYE_SIZE), 0.55f);
        drag(face.sliderFor(EditorScreen.FIELD_TEETH), 0.8f);
        drag(face.sliderFor(EditorScreen.FIELD_BLUSH), 0.45f);
        face.setPreview(ImageEngine.render(pv, face.params.copy(), true, mesh, mask, 240, 360));
        shoot(face, "/tmp/shots/shot-face.png");

        // CROP
        EditorScreen crop = screen(ctx);
        crop.setOriginal(pv);
        crop.setPreview(ImageEngine.render(pv, crop.params.copy(), false, mesh, mask, 240, 360));
        thumbs(crop, pv);
        crop.setStatus("Drag the frame");
        crop.showPanel(EditorScreen.TAB_CROP_INDEX);
        layout(crop);
        crop.applyPreset(6);
        crop.setPreview(ImageEngine.render(pv, crop.params.copy(), false, mesh, mask, 240, 360));
        shoot(crop, "/tmp/shots/shot-crop.png");

        // BODY, on a full-length photo with its own segmentation mask
        Bitmap body = BitmapFactory.decodeFile("/tmp/body2.jpg");
        Bitmap bpv = ImageEngine.downscale(body, 1080);
        int mw = 200, mh = Math.round(200 * bpv.getHeight() / (float) bpv.getWidth());
        float[] bmask = loadMask("/tmp/shots/body-mask.png", mw, mh);
        Mesh none = Mesh.of(new float[0], new float[0]);
        EditorScreen b = screen(ctx);
        b.setOriginal(bpv);
        b.setPreview(bpv);
        thumbs(b, bpv);
        b.setStatus("Person found");
        b.showPanel(EditorScreen.TAB_BODY_INDEX);
        layout(b);
        drag(b.sliderFor(EditorScreen.FIELD_WAIST), 0.7f);
        drag(b.sliderFor(EditorScreen.FIELD_LEGS), 0.45f);
        b.setPreview(ImageEngine.render(bpv, b.params.copy(), true, none, bmask, mw, mh));
        shoot(b, "/tmp/shots/shot-body.png");
    }
}
