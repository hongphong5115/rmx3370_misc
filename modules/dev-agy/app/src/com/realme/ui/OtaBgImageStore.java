package com.realme.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;
import com.realme.config.ConfigStore;
import com.realme.config.OtaBgProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Background EXIF-aware import, 328:124 center-crop, atomic JPEG save, and preview cache. */
final class OtaBgImageStore {

    static final int TARGET_ASPECT_W = 328, TARGET_ASPECT_H = 124;
    private static final int MAX_OUT_W = TARGET_ASPECT_W * 4, MAX_OUT_H = TARGET_ASPECT_H * 4;

    private static final Object LOCK = new Object();
    private static long sMtime = -1L, sLength = -1L;
    private static Bitmap sPreview;

    private OtaBgImageStore() {}

    static Bitmap getCachedPreviewIfFresh(File file) {
        if (!file.isFile()) return null;
        long m = file.lastModified(), l = file.length();
        synchronized (LOCK) {
            return (sPreview != null && !sPreview.isRecycled() && sMtime == m && sLength == l) ? sPreview : null;
        }
    }

    static Bitmap loadOrCachePreview(File file) {
        if (!file.isFile()) { clearPreviewCache(); return null; }
        Bitmap cached = getCachedPreviewIfFresh(file);
        if (cached != null) return cached;
        long m = file.lastModified(), l = file.length();
        Bitmap decoded = null;
        try { decoded = BitmapFactory.decodeFile(file.getAbsolutePath()); }
        catch (OutOfMemoryError | RuntimeException e) { Log.w(ConfigStore.TAG, "Preview decode err", e); }
        synchronized (LOCK) { sPreview = decoded; sMtime = m; sLength = l; }
        return decoded;
    }

    static void clearPreviewCache() {
        synchronized (LOCK) { sPreview = null; sMtime = -1L; sLength = -1L; }
    }

    static boolean importAndSaveImage(Context ctx, Uri uri) {
        if (ctx == null || uri == null) return false;
        ContentResolver cr = ctx.getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = cr.openInputStream(uri)) {
            if (is == null) return false;
            BitmapFactory.decodeStream(is, null, bounds);
        } catch (IOException | RuntimeException e) { Log.w(ConfigStore.TAG, "Image bounds err", e); return false; }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

        int sample = 1, longest = Math.max(bounds.outWidth, bounds.outHeight);
        while ((longest / sample) > (MAX_OUT_W * 2)) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;

        Bitmap decoded = null, cropped = null;
        File outFile = OtaBgProvider.getImageFile(ctx);
        File tmpFile = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
        try {
            try (InputStream is = cr.openInputStream(uri)) {
                if (is == null) return false;
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) return false;
            decoded = applyExif(cr, uri, decoded);
            cropped = centerCropAndCap(decoded);
            try (FileOutputStream fos = new FileOutputStream(tmpFile)) {
                if (!cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos)) { tmpFile.delete(); return false; }
                fos.flush();
            }
        } catch (IOException | OutOfMemoryError | RuntimeException e) {
            Log.w(ConfigStore.TAG, "Import OTA bg err", e);
            tmpFile.delete();
            return false;
        } finally {
            if (cropped != null && cropped != decoded && !cropped.isRecycled()) cropped.recycle();
            if (decoded != null && !decoded.isRecycled()) decoded.recycle();
        }
        if (!tmpFile.renameTo(outFile)) { tmpFile.delete(); return false; }
        return outFile.isFile() && outFile.length() > 0L;
    }

    private static Bitmap applyExif(ContentResolver cr, Uri uri, Bitmap bmp) {
        int orient = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream is = cr.openInputStream(uri)) {
            if (is != null) orient = new ExifInterface(is).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException ignored) {}
        Matrix m = new Matrix();
        switch (orient) {
            case ExifInterface.ORIENTATION_ROTATE_90: m.postRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.postRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.postRotate(270); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.postScale(1, -1); break;
            default: return bmp;
        }
        try {
            Bitmap rot = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rot != bmp) bmp.recycle();
            return rot;
        } catch (OutOfMemoryError | RuntimeException e) { return bmp; }
    }

    private static Bitmap centerCropAndCap(Bitmap src) {
        int sw = src.getWidth(), sh = src.getHeight();
        float target = TARGET_ASPECT_W / (float) TARGET_ASPECT_H, cur = sw / (float) sh;
        int x = 0, y = 0, w = sw, h = sh;
        if (cur > target) { w = Math.max(1, Math.round(sh * target)); x = (sw - w) / 2; }
        else if (cur < target) { h = Math.max(1, Math.round(sw / target)); y = (sh - h) / 2; }
        Bitmap cropped = Bitmap.createBitmap(src, x, y, w, h);
        if (w <= MAX_OUT_W && h <= MAX_OUT_H) return cropped;
        try {
            Bitmap scaled = Bitmap.createScaledBitmap(cropped, MAX_OUT_W, MAX_OUT_H, true);
            if (scaled != cropped && cropped != src) cropped.recycle();
            return scaled;
        } catch (OutOfMemoryError | RuntimeException e) {
            if (cropped != src && !cropped.isRecycled()) cropped.recycle();
            throw e;
        }
    }
}
