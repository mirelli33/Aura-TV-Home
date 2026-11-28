package com.gathin.tvhome;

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

/**
 * Minimal, zero-dependency, read-only ContentProvider that exposes only the downloaded OTA update APK
 * inside cache/updates/GathinTVHome-update.apk to Android TV's PackageInstaller.
 */
public final class UpdateFileProvider extends ContentProvider {

    public static final String APK_FILE_NAME = "GathinTVHome-update.apk";
    private static final String MIME_APK = "application/vnd.android.package-archive";

    public static File getUpdateApkFile(Context ctx) {
        File dir = new File(ctx.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, APK_FILE_NAME);
    }

    public static Uri getUpdateApkUri(Context ctx) {
        return Uri.parse("content://" + ctx.getPackageName() + ".ota/" + APK_FILE_NAME);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && !mode.equals("r")) {
            throw new SecurityException("Read-only provider");
        }
        Context ctx = getContext();
        if (ctx == null || uri == null || !("/" + APK_FILE_NAME).equals(uri.getPath())) {
            throw new FileNotFoundException("Unknown OTA file");
        }
        File file = getUpdateApkFile(ctx);
        if (!file.isFile() || file.length() < 10_000) {
            throw new FileNotFoundException("OTA APK missing");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return MIME_APK;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context ctx = getContext();
        File file = ctx != null ? getUpdateApkFile(ctx) : null;
        long size = (file != null && file.isFile()) ? file.length() : 0L;
        String[] cols = (projection != null && projection.length > 0)
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = APK_FILE_NAME;
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = size;
            else row[i] = null;
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
