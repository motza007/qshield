package com.pmdeveloper.qshield;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Loads EXIF-oriented photos safely, applies Mosaic / Blur / Solid Bar redaction inside active boxes,
 * and writes zero-EXIF GPS-free output via MediaStore or Share FileProvider.
 */
public final class PrivacyRedactor {
    private PrivacyRedactor() {}

    public static Bitmap loadOrientedBitmap(Context ctx, Uri uri, int maxSide) throws Exception {
        ContentResolver cr = ctx.getContentResolver();
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream is = cr.openInputStream(uri)) {
            if (is != null) {
                ExifInterface exif = new ExifInterface(is);
                orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (Exception ignored) {
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = cr.openInputStream(uri)) {
            BitmapFactory.decodeStream(is, null, bounds);
        }
        int sample = 1;
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        while (longest / sample > maxSide && maxSide > 0) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;

        Bitmap raw;
        try (InputStream is = cr.openInputStream(uri)) {
            raw = BitmapFactory.decodeStream(is, null, opts);
        }
        if (raw == null) throw new IllegalStateException("Cannot decode image");

        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: m.postRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.postRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.postRotate(270); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.preScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.preScale(1, -1); break;
            default: return raw;
        }
        Bitmap rotated = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), m, true);
        if (rotated != raw) raw.recycle();
        return rotated;
    }

    public static Bitmap renderRedacted(Bitmap source, List<PrivacyBox> boxes, int style) {
        Bitmap out = source.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setFilterBitmap(true);

        for (PrivacyBox box : boxes) {
            if (!box.active) continue;
            applyBox(c, source, box.rect, style, p);
        }
        return out;
    }

    public static void applyBox(Canvas canvas, Bitmap src, RectF rf, int style, Paint paint) {
        Rect r = new Rect(
                Math.max(0, Math.round(rf.left)),
                Math.max(0, Math.round(rf.top)),
                Math.min(src.getWidth(), Math.round(rf.right)),
                Math.min(src.getHeight(), Math.round(rf.bottom)));
        if (r.width() < 2 || r.height() < 2) return;

        if (style == PrivacyBox.STYLE_BAR) {
            paint.reset();
            paint.setColor(Color.parseColor("#0F172A"));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(new RectF(r), 6f, 6f, paint);
            return;
        }

        Bitmap patch = Bitmap.createBitmap(src, r.left, r.top, r.width(), r.height());
        if (style == PrivacyBox.STYLE_MOSAIC) {
            int blocksX = Math.max(4, Math.min(18, r.width() / 22));
            int blocksY = Math.max(3, Math.min(18, r.height() / 22));
            Bitmap tiny = Bitmap.createScaledBitmap(patch, blocksX, blocksY, false);
            Paint pxPaint = new Paint();
            pxPaint.setFilterBitmap(false);
            canvas.drawBitmap(tiny, new Rect(0, 0, tiny.getWidth(), tiny.getHeight()), r, pxPaint);
            tiny.recycle();
        } else {
            // Multi-pass fast Gaussian-like blur via smooth bilinear downscale + upscale
            int blurW = Math.max(4, r.width() / 16);
            int blurH = Math.max(4, r.height() / 16);
            Bitmap mid = Bitmap.createScaledBitmap(patch, blurW, blurH, true);
            Bitmap smooth = Bitmap.createScaledBitmap(mid, r.width(), r.height(), true);
            paint.reset();
            paint.setFilterBitmap(true);
            canvas.drawBitmap(smooth, null, r, paint);
            mid.recycle();
            smooth.recycle();
        }
        patch.recycle();
    }

    public static class SaveResult {
        public String fileName;
        public Uri mediaUri;
    }

    public static SaveResult saveCleanToGallery(Context ctx, Bitmap redacted) throws Exception {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String name = "QShield_" + ts + ".jpg";
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/QShield");
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
        }
        ContentResolver cr = ctx.getContentResolver();
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new IllegalStateException("MediaStore insert failed");
        try (OutputStream os = cr.openOutputStream(uri)) {
            if (os == null) throw new IllegalStateException("Cannot open output stream");
            // Bitmap.compress writes clean JPEG without EXIF GPS or camera serials
            redacted.compress(Bitmap.CompressFormat.JPEG, 94, os);
            os.flush();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        }
        SaveResult res = new SaveResult();
        res.fileName = name;
        res.mediaUri = uri;
        return res;
    }

    public static Uri writeShareCache(Context ctx, Bitmap redacted) throws Exception {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File file = new File(ShieldShareProvider.getSharedDir(ctx), "QShield_" + ts + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(file)) {
            redacted.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.flush();
        }
        return ShieldShareProvider.getUriForFile(file);
    }
}
