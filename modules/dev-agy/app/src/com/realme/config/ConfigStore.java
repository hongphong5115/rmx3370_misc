package com.realme.config;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;

/**
 * Isolated SharedPreferences store + payload-free live reload broadcast.
 * Only com.realme's UID can write the Vector-isolated prefs file; hooked processes
 * react to ACTION_RELOAD strictly by re-reading XSharedPreferences.
 */
public final class ConfigStore {

    public static final String PACKAGE_NAME = ActionSpec.PACKAGE_NAME;
    public static final String TAG = "RealmeTweak";

    public static final String PREFS_NAME = "com_realme_prefs";
    public static final String PREF_CONFIG_JSON = "config_json";
    public static final String ACTION_RELOAD = "com.realme.ACTION_RELOAD";

    public static final String HINT_POWER_LONG_PRESS = "com.realme.POWER_LONG_PRESS";
    public static final String HINT_DOCK_LONG_PRESS = "com.realme.DOCK_LONG_PRESS";
    public static final String EXTRA_CORNER_SIDE = "com.realme.CORNER_SIDE";
    public static final String SIDE_LEFT = "left";
    public static final String SIDE_RIGHT = "right";

    public static final String PKG_SYSTEMUI = "com.android.systemui";
    public static final String PKG_LAUNCHER = "com.android.launcher";
    public static final String PKG_SETTINGS = "com.android.settings";
    public static final String PKG_GEMINI = "com.google.android.apps.bard";
    public static final String PKG_WALLET = "com.google.android.apps.walletnfcrel";
    public static final String PKG_GMS = "com.google.android.gms";
    public static final String GMS_QR_SCANNER_ACTIVITY =
            "com.google.android.gms.mlkit.barcode.ui.PlatformBarcodeScanningActivityProxy";
    public static final String GMS_QR_SCANNER_COMPONENT = PKG_GMS + "/" + GMS_QR_SCANNER_ACTIVITY;
    public static final String ACTION_INTENT_GMS_QR_SCAN =
            "com.google.android.gms.mlkit_barcode_ui.SCAN_QR_CODE";

    private static final String[] RELOAD_TARGETS = {
            "android", PKG_SYSTEMUI, PKG_LAUNCHER, PKG_SETTINGS
    };

    private ConfigStore() {}

    @SuppressWarnings("deprecation")
    public static SharedPreferences getPrefs(Context context) {
        Context appCtx = resolveAppContext(context);
        try {
            return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE);
        } catch (SecurityException e) {
            return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }
    }

    public static ConfigData loadLocal(Context context) {
        if (context == null) return new ConfigData();
        String raw = getPrefs(context).getString(PREF_CONFIG_JSON, null);
        ConfigData parsed = !TextUtils.isEmpty(raw) ? ConfigData.parseValidatedJson(raw) : null;
        return parsed != null ? parsed : new ConfigData();
    }

    /** Commits JSON synchronously to Vector-isolated prefs and pings hooked processes to reload. */
    public static void saveAndNotify(Context context, String json, boolean clearFirst) {
        if (context == null || TextUtils.isEmpty(json)) return;
        SharedPreferences.Editor editor = getPrefs(context).edit();
        if (clearFirst) editor.clear();
        editor.putString(PREF_CONFIG_JSON, json).commit();
        broadcastReload(context);
    }

    public static void broadcastReload(Context context) {
        if (context == null) return;
        Context appCtx = resolveAppContext(context);
        for (String target : RELOAD_TARGETS) {
            Intent intent = new Intent(ACTION_RELOAD)
                    .setPackage(target)
                    .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
            appCtx.sendBroadcast(intent);
        }
    }

    private static Context resolveAppContext(Context context) {
        Context appCtx = context.getApplicationContext();
        return appCtx != null ? appCtx : context;
    }
}
