package com.jasonsami.zayn;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Window;
import android.widget.Toast;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements EditorScreen.Listener {

    private static final int PICK_IMAGE = 1001;
    private static final int PREVIEW_SIDE = 1080;
    private static final int FULL_SIDE = 2400;
    private static final int THUMB_SIDE = 132;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private EditorScreen screen;
    private Bitmap full;
    private Bitmap preview;
    private int generation;
    private boolean rendering;
    private boolean dirty;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Theme.BG);
        w.setNavigationBarColor(Theme.BG);
        screen = new EditorScreen(this, this);
        setContentView(screen.getView());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }

    // ---- EditorScreen.Listener -------------------------------------------

    @Override
    public void onRequestPick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, PICK_IMAGE);
        } catch (Exception e) {
            toast("No gallery app found");
        }
    }

    @Override
    public void onRequestSave() {
        if (full == null) {
            onRequestPick();
            return;
        }
        screen.setBusy(true);
        screen.setStatus("Rendering full size\u2026");
        final Params p = screen.params.copy();
        worker.execute(new Runnable() {
            public void run() {
                Bitmap out = null;
                try {
                    out = ImageEngine.render(full, p);
                    final Uri uri = SaveUtil.saveJpeg(MainActivity.this, out,
                            "Zayn_" + System.currentTimeMillis() + ".jpg");
                    ui.post(new Runnable() {
                        public void run() {
                            screen.setBusy(false);
                            screen.setStatus("Saved to Pictures/" + SaveUtil.ALBUM);
                            toast("Saved to Pictures/" + SaveUtil.ALBUM);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            screen.setBusy(false);
                            screen.setStatus("Could not save");
                            toast("Could not save: " + e.getMessage());
                        }
                    });
                } finally {
                    if (out != null) out.recycle();
                }
            }
        });
    }

    @Override
    public void onParamsChanged(boolean commit) {
        dirty = true;
        if (!rendering) pump();
    }

    // ---- rendering --------------------------------------------------------

    private void pump() {
        if (!dirty || preview == null || preview.isRecycled()) return;
        dirty = false;
        rendering = true;
        final int gen = ++generation;
        final Params p = screen.params.copy();
        final Bitmap src = preview;
        worker.execute(new Runnable() {
            public void run() {
                final Bitmap out = ImageEngine.render(src, p);
                ui.post(new Runnable() {
                    public void run() {
                        rendering = false;
                        if (gen == generation) {
                            screen.setPreview(out);
                            screen.setStatus(describe(p));
                        } else {
                            out.recycle();
                        }
                        pump();
                    }
                });
            }
        });
    }

    private String describe(Params p) {
        if (p.preset >= 0 && p.preset < Preset.ALL.length) {
            return p.preset == 0 ? "Original photo" : Preset.ALL[p.preset].name + " applied";
        }
        return "Custom edit";
    }

    // ---- loading ----------------------------------------------------------

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_IMAGE || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        screen.setStatus("Loading photo\u2026");
        worker.execute(new Runnable() {
            public void run() {
                try {
                    final Bitmap loaded = decode(uri);
                    final Bitmap prev = ImageEngine.downscale(loaded, PREVIEW_SIDE);
                    ui.post(new Runnable() {
                        public void run() {
                            full = loaded;
                            preview = prev;
                            screen.setOriginal(prev);
                            screen.setPreview(prev);
                            screen.setStatus("Original photo");
                            dirty = true;
                            if (!rendering) pump();
                            buildThumbs(prev);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            screen.setStatus("Could not open that photo");
                            toast("Could not open that photo");
                        }
                    });
                }
            }
        });
    }

    private void buildThumbs(final Bitmap src) {
        worker.execute(new Runnable() {
            public void run() {
                final Bitmap small = ImageEngine.downscale(src, THUMB_SIDE);
                final Bitmap[] thumbs = new Bitmap[Preset.ALL.length];
                for (int i = 0; i < Preset.ALL.length; i++) {
                    Params p = new Params();
                    Preset.ALL[i].applyTo(p);
                    p.preset = i;
                    thumbs[i] = ImageEngine.render(small, p);
                }
                ui.post(new Runnable() {
                    public void run() {
                        screen.setThumbs(thumbs);
                    }
                });
            }
        });
    }

    private Bitmap decode(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(in, null, bounds);
        if (in != null) in.close();
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new Exception("Not an image");

        int sample = 1;
        int longSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (longSide / sample > FULL_SIDE * 2) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        in = getContentResolver().openInputStream(uri);
        Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
        if (in != null) in.close();
        if (bmp == null) throw new Exception("Decode failed");

        int rotation = 0;
        try {
            InputStream ex = getContentResolver().openInputStream(uri);
            ExifInterface exif = new ExifInterface(ex);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
            else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
            else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
            ex.close();
        } catch (Exception ignored) {
        }
        if (rotation != 0) {
            Matrix m = new Matrix();
            m.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rotated != bmp) bmp.recycle();
            bmp = rotated;
        }
        return bmp;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
