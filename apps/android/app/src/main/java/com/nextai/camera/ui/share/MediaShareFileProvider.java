package com.nextai.camera.ui.share;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Log;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Locale;

/**
 * Hardened read-only ContentProvider that exposes captured Time Now photos, videos,
 * and reports stored inside internal app storage (files/timenow_photos) to external
 * messaging apps (Zalo, Messenger, WhatsApp, Telegram, etc.) via granted content:// URIs.
 */
public final class MediaShareFileProvider extends ContentProvider {

    private static final String TAG = "MediaShareFileProvider";
    public static final String AUTHORITY = "com.photo.gps.timenow.mediashare";
    private static final String MEDIA_SUBDIR = "timenow_photos";
    private static final String[] DEFAULT_COLUMNS = new String[]{
        OpenableColumns.DISPLAY_NAME,
        OpenableColumns.SIZE
    };

    public static Uri buildUriForFile(Context ctx, File file) {
        if (ctx == null || file == null || !file.exists() || file.length() <= 0L) {
            return null;
        }
        String fileName = file.getName();
        if (!isSafeFileName(fileName)) {
            Log.w(TAG, "Rejected unsafe media filename for share: " + fileName);
            return null;
        }
        try {
            File baseDir = new File(ctx.getFilesDir(), MEDIA_SUBDIR).getCanonicalFile();
            File canonical = file.getCanonicalFile();
            String prefix = baseDir.getPath() + File.separator;
            if (!canonical.getPath().startsWith(prefix)) {
                Log.w(TAG, "File is outside shareable timenow_photos directory: " + canonical.getPath());
                return null;
            }
            return new Uri.Builder()
                    .scheme("content")
                    .authority(AUTHORITY)
                    .appendPath(fileName)
                    .build();
        } catch (IOException ioe) {
            Log.w(TAG, "Canonical path resolution failed: " + ioe.getMessage(), ioe);
            return null;
        }
    }

    public static boolean isSafeFileName(String name) {
        if (name == null || name.isEmpty() || name.length() > 160) {
            return false;
        }
        if (name.contains("..") || name.contains("/") || name.contains("\\") || name.indexOf('\0') >= 0) {
            return false;
        }
        return true;
    }

    public static String resolveMimeType(String fileName) {
        if (fileName == null) {
            return "application/octet-stream";
        }
        String lower = fileName.toLowerCase(Locale.US);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".zip")) return "application/zip";
        if (lower.endsWith(".kmz")) return "application/vnd.google-earth.kmz";
        if (lower.endsWith(".xls")) return "application/vnd.ms-excel";
        return "application/octet-stream";
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        String seg = (uri != null) ? uri.getLastPathSegment() : null;
        return resolveMimeType(seg);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File target = resolveAuthorizedFile(uri);
        if (target == null || !target.exists()) {
            return new MatrixCursor(projection != null ? projection : DEFAULT_COLUMNS, 0);
        }
        String[] cols = (projection != null && projection.length > 0) ? projection : DEFAULT_COLUMNS;
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                row[i] = target.getName();
            } else if (OpenableColumns.SIZE.equals(cols[i])) {
                row[i] = target.length();
            } else {
                row[i] = null;
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && !"r".equals(mode)) {
            throw new SecurityException("MediaShareFileProvider is strictly read-only");
        }
        File target = resolveAuthorizedFile(uri);
        if (target == null || !target.exists()) {
            throw new FileNotFoundException("Media file not found for URI: " + uri);
        }
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only media provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only media provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only media provider");
    }

    private File resolveAuthorizedFile(Uri uri) {
        Context ctx = getContext();
        if (ctx == null || uri == null) {
            return null;
        }
        String fileName = uri.getLastPathSegment();
        if (!isSafeFileName(fileName)) {
            Log.w(TAG, "Blocked invalid share URI segment: " + fileName);
            return null;
        }
        try {
            File baseDir = new File(ctx.getFilesDir(), MEDIA_SUBDIR).getCanonicalFile();
            File candidate = new File(baseDir, fileName).getCanonicalFile();
            String prefix = baseDir.getPath() + File.separator;
            if (!candidate.getPath().startsWith(prefix)) {
                Log.w(TAG, "Blocked path traversal attempt: " + candidate.getPath());
                return null;
            }
            return candidate;
        } catch (IOException ioe) {
            Log.w(TAG, "Failed to resolve media file: " + ioe.getMessage(), ioe);
            return null;
        }
    }
}
