package com.realme.config;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * Exposes the user-selected About Device OTA card background image read-only
 * strictly to com.realme itself or com.android.settings (system UID 1000).
 */
public final class OtaBgProvider extends ContentProvider {

    public static final String AUTHORITY = "com.realme.otabg";
    public static final String PATH_OTA_CARD_BG = "ota_card_bg";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/" + PATH_OTA_CARD_BG);
    private static final String EXPECTED_PATH = "/" + PATH_OTA_CARD_BG;
    private static final int PER_USER_RANGE = 100000;

    public static File getImageFile(Context ctx) {
        return new File(ctx.getFilesDir(), "ota_card_bg.jpg");
    }

    private void enforceCallerAuthorized() {
        int uid = Binder.getCallingUid();
        if (uid == Process.myUid()) return;
        if ((uid % PER_USER_RANGE) == Process.SYSTEM_UID
                && ConfigStore.PKG_SETTINGS.equals(getCallingPackage())) {
            return;
        }
        throw new SecurityException("Unauthorized caller uid=" + uid + " pkg=" + getCallingPackage());
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public String getType(Uri uri) {
        enforceCallerAuthorized();
        return (uri != null && EXPECTED_PATH.equals(uri.getPath())) ? "image/jpeg" : null;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        enforceCallerAuthorized();
        if (!"r".equals(mode)) throw new SecurityException("Read-only provider");
        if (uri == null || !EXPECTED_PATH.equals(uri.getPath())) {
            throw new FileNotFoundException("Unknown uri: " + uri);
        }
        Context ctx = getContext();
        File file = ctx != null ? getImageFile(ctx) : null;
        if (file == null || !file.isFile() || file.length() <= 0L) {
            throw new FileNotFoundException("OTA background image missing");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri u, String[] p, String s, String[] sa, String so) {
        enforceCallerAuthorized();
        return null;
    }

    @Override public Uri insert(Uri u, ContentValues v) { enforceCallerAuthorized(); throw new UnsupportedOperationException("Read-only"); }
    @Override public int delete(Uri u, String s, String[] sa) { enforceCallerAuthorized(); throw new UnsupportedOperationException("Read-only"); }
    @Override public int update(Uri u, ContentValues v, String s, String[] sa) { enforceCallerAuthorized(); throw new UnsupportedOperationException("Read-only"); }
}
