package com.realme.xposed;

import android.content.Context;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ProcessConfigCache;

/** Coordinates com.android.settings hooks (About Device OTA card background). */
public final class SettingsHook {

    static final ProcessConfigCache CONFIG = new ProcessConfigCache("settings");

    private SettingsHook() {}

    public static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        CONFIG.addListener(OtaCardSettingsHook::onConfigUpdated);
        CONFIG.bindToApplicationCreate();
        OtaCardSettingsHook.init(lpparam.classLoader);
    }

    static ConfigData getConfig(Context ctx) {
        if (!CONFIG.isStarted() && ctx != null) CONFIG.ensureStarted(ctx);
        return CONFIG.get();
    }
}
