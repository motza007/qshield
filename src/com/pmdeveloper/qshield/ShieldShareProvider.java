package com.pmdeveloper.qshield;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Locale;

/**
 * Zero-dependency ContentProvider for sharing redacted EXIF-free photos.
 */
public class ShieldShareProvider extends ContentProvider {
    public static final String AUTHORITY = "com.pmdeveloper.qshield.share";
    public static final String SHARED_SUBDIR = "shared";

    public static File getSharedDir(Context ctx) {
        File dir = new File(ctx.getCacheDir(), SHARED_SUBDIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static Uri getUriForFile(File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(file.getName())
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolveFile(Uri uri) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null || uri == null) throw new FileNotFoundException("Invalid share URI");
        String last = uri.getLastPathSegment();
        if (last == null || last.isEmpty() || last.contains("..")
                || last.contains("/") || last.contains("\\")) {
            throw new FileNotFoundException("Invalid file name");
        }
        File sharedDir = getSharedDir(ctx);
        File target = new File(sharedDir, new File(last).getName());
        try {
            String dirCanon = sharedDir.getCanonicalPath();
            String fileCanon = target.getCanonicalPath();
            if (!fileCanon.startsWith(dirCanon + File.separator)) {
                throw new FileNotFoundException("Access denied outside shared directory");
            }
        } catch (IOException e) {
            throw new FileNotFoundException("Canonical path check failed");
        }
        return target;
    }

    @Override
    public String getType(Uri uri) {
        if (uri == null || uri.getLastPathSegment() == null) return "image/jpeg";
        String lower = uri.getLastPathSegment().toLowerCase(Locale.US);
        return lower.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(resolveFile(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        try {
            File file = resolveFile(uri);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = file.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = file.length();
            }
            cursor.addRow(row);
        } catch (FileNotFoundException ignored) {
        }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
