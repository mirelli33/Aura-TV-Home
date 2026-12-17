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
 * Minimal, zero-dependency, read-only ContentProvider that exposes only the whitelisted
 * OTA update APK (AuraTVHome-update.apk) and TV Aura remote Sideload APK (AuraTV-sideload.apk)
 * inside cache/updates/ to Android TV's native PackageInstaller.
 */
public final class UpdateFileProvider extends ContentProvider {

    public static final String APK_FILE_NAME = "AuraTVHome-update.apk";
    public static final String SIDELOAD_FILE_NAME = "AuraTV-sideload.apk";
    private static final String MIME_APK = "application/vnd.android.package-archive";

    public static File getUpdateApkFile(Context ctx) {
        return getWhitelistedFile(ctx, APK_FILE_NAME);
    }

    public static File getSideloadApkFile(Context ctx) {
        return getWhitelistedFile(ctx, SIDELOAD_FILE_NAME);
    }

    private static File getWhitelistedFile(Context ctx, String name) {
        File dir = new File(ctx.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, name);
    }

    public static Uri getUpdateApkUri(Context ctx) {
        return Uri.parse("content://" + ctx.getPackageName() + ".ota/" + APK_FILE_NAME);
    }

    public static Uri getSideloadApkUri(Context ctx) {
        return Uri.parse("content://" + ctx.getPackageName() + ".ota/" + SIDELOAD_FILE_NAME);
    }

    /** Validates ZIP/APK magic header (PK\x03\x04). */
    public static boolean hasValidApkMagic(byte[] header, int len) {
        return header != null && len >= 4
                && header[0] == 0x50
                && header[1] == 0x4B
                && header[2] == 0x03
                && header[3] == 0x04;
    }

    private static File resolveAllowedUri(Context ctx, Uri uri) {
        if (ctx == null || uri == null || uri.getPath() == null) return null;
        String p = uri.getPath();
        if (("/" + APK_FILE_NAME).equals(p)) return getUpdateApkFile(ctx);
        if (("/" + SIDELOAD_FILE_NAME).equals(p)) return getSideloadApkFile(ctx);
        return null;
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
        File file = resolveAllowedUri(getContext(), uri);
        if (file == null || !file.isFile() || file.length() < 4_096) {
            throw new FileNotFoundException("APK missing or not whitelisted");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return MIME_APK;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File file = resolveAllowedUri(getContext(), uri);
        String displayName = file != null ? file.getName() : APK_FILE_NAME;
        long size = (file != null && file.isFile()) ? file.length() : 0L;
        String[] cols = (projection != null && projection.length > 0)
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = displayName;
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
