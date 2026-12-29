package com.sqube.lekka;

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

/** Lets the app the user picked read one shared file. Android gives that app the right for this file only. */
public final class Shared extends ContentProvider {
    /** An empty folder for the next file. Older ones are removed after a day, when no app needs them any more. */
    static File folder(Context c) {
        File dir = new File(c.getCacheDir(), "shared");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException("no space for shared files");
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) if (f.lastModified() < System.currentTimeMillis() - 86_400_000L) f.delete();
        return dir;
    }

    static Uri uri(Context c, File f) {
        return new Uri.Builder().scheme("content").authority(c.getPackageName() + ".shared").appendPath(f.getName()).build();
    }

    private File file(Uri uri) {
        String name = uri.getLastPathSegment();
        File[] all = new File(getContext().getCacheDir(), "shared").listFiles();
        if (name != null && all != null) for (File f : all) if (f.getName().equals(name)) return f; // only names that exist, so no way out of the folder
        return null;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = file(uri);
        if (f == null || !mode.equals("r")) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        String name = String.valueOf(uri.getLastPathSegment());
        return name.endsWith(".pdf") ? "application/pdf" : name.endsWith(".csv") ? "text/csv" : "application/octet-stream";
    }

    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        MatrixCursor c = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        File f = file(uri);
        if (f != null) c.addRow(new Object[] {f.getName(), f.length()});
        return c;
    }

    @Override public boolean onCreate() {
        return true;
    }

    @Override public Uri insert(Uri uri, ContentValues v) {
        return null;
    }

    @Override public int delete(Uri uri, String where, String[] args) {
        return 0;
    }

    @Override public int update(Uri uri, ContentValues v, String where, String[] args) {
        return 0;
    }
}
