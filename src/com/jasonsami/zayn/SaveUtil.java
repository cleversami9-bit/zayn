package com.jasonsami.zayn;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.OutputStream;

public final class SaveUtil {
    private SaveUtil() {}

    public static final String ALBUM = "Zayn";

    public static Uri saveJpeg(Context c, Bitmap bmp, String displayName) throws IOException {
        ContentResolver cr = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, displayName);
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000L);
        boolean pending = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
        if (pending) {
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM);
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
        }
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new IOException("MediaStore refused the insert");
        OutputStream os = cr.openOutputStream(uri);
        if (os == null) throw new IOException("Could not open the output stream");
        try {
            if (!bmp.compress(Bitmap.CompressFormat.JPEG, 94, os)) throw new IOException("JPEG encode failed");
        } finally {
            os.close();
        }
        if (pending) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        }
        return uri;
    }
}
