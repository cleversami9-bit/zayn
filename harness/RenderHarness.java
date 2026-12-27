import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import com.jasonsami.zayn.EditorScreen;
import com.jasonsami.zayn.ImageEngine;
import com.jasonsami.zayn.Params;
import com.jasonsami.zayn.Preset;
import com.jasonsami.zayn.SliderView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RenderHarness {

    private static final int W = 1080;
    private static final int H = 2280;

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
        System.out.println("wrote " + path + " " + out.getWidth() + "x" + out.getHeight());
    }

    private void drag(SliderView v, float fraction) {
        int w = v.getWidth();
        int inset = (int) (9 * v.getResources().getDisplayMetrics().density);
        float x = inset + fraction * (w - 2 * inset);
        long t = 1000;
        int y = v.getHeight() / 2;
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_MOVE, x, y, 0));
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 90, MotionEvent.ACTION_UP, x, y, 0));
    }

    @Test
    public void render() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        System.out.println("density=" + ctx.getResources().getDisplayMetrics().density);

        Bitmap src = BitmapFactory.decodeStream(new FileInputStream("/tmp/harness-photo.jpg"));
        System.out.println("source photo " + src.getWidth() + "x" + src.getHeight());
        Bitmap preview = ImageEngine.downscale(src, 1080);

        EditorScreen screen = new EditorScreen(ctx, new EditorScreen.Listener() {
            public void onRequestPick() { }
            public void onRequestSave() { }
            public void onRequestShare() { }
            public void onCropModeChanged(boolean c) { }
            public void onBrushModeChanged(int m) { }
            public void onParamsChanged(boolean commit) { }
        });
        screen.setOriginal(preview);
        screen.setPreview(preview);
        screen.setStatus("Original photo");

        Bitmap small = ImageEngine.downscale(preview, 132);
        Bitmap[] thumbs = new Bitmap[Preset.ALL.length];
        for (int i = 0; i < Preset.ALL.length; i++) {
            Params p = new Params();
            Preset.ALL[i].applyTo(p);
            p.preset = i;
            thumbs[i] = ImageEngine.render(small, p);
        }
        screen.setThumbs(thumbs);

        shoot(screen, "/tmp/shots/01-presets.png");

        screen.applyPreset(Preset.indexOfName("Dusk"));
        screen.setPreview(ImageEngine.render(preview, screen.params.copy()));
        screen.setStatus("Dusk applied");
        shoot(screen, "/tmp/shots/02-dusk.png");

        screen.showPanel(1);
        layout(screen);
        drag(screen.sliderFor(EditorScreen.FIELD_EXPOSURE), 0.66f);
        drag(screen.sliderFor(EditorScreen.FIELD_CONTRAST), 0.58f);
        System.out.println("after drags exposure=" + screen.params.exposure + " contrast=" + screen.params.contrast);
        screen.setPreview(ImageEngine.render(preview, screen.params.copy()));
        screen.setStatus("Custom edit");
        shoot(screen, "/tmp/shots/03-light.png");

        screen.showPanel(3);
        layout(screen);
        drag(screen.sliderFor(EditorScreen.FIELD_SMOOTH), 0.72f);
        drag(screen.sliderFor(EditorScreen.FIELD_GLOW), 0.40f);
        drag(screen.sliderFor(EditorScreen.FIELD_SHARPEN), 0.30f);
        System.out.println("retouch smooth=" + screen.params.smooth + " glow=" + screen.params.glow + " sharpen=" + screen.params.sharpen);
        screen.setPreview(ImageEngine.render(preview, screen.params.copy()));
        shoot(screen, "/tmp/shots/04-retouch.png");

        Params finalParams = screen.params.copy();
        Bitmap fullOut = ImageEngine.render(src, finalParams);
        FileOutputStream os = new FileOutputStream("/tmp/shots/05-after-full.jpg");
        fullOut.compress(Bitmap.CompressFormat.JPEG, 94, os);
        os.close();
        FileOutputStream os2 = new FileOutputStream("/tmp/shots/05-before-full.jpg");
        src.compress(Bitmap.CompressFormat.JPEG, 94, os2);
        os2.close();
        System.out.println("saved full-res edit " + fullOut.getWidth() + "x" + fullOut.getHeight());

        EditorScreen empty = new EditorScreen(ctx, new EditorScreen.Listener() {
            public void onRequestPick() { }
            public void onRequestSave() { }
            public void onRequestShare() { }
            public void onCropModeChanged(boolean c) { }
            public void onBrushModeChanged(int m) { }
            public void onParamsChanged(boolean commit) { }
        });
        shoot(empty, "/tmp/shots/00-empty.png");
    }
}
