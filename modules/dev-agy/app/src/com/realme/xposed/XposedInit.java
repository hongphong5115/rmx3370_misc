package com.realme.xposed;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ColorOs13Symbols;
import java.util.concurrent.atomic.AtomicBoolean;

public final class XposedInit implements IXposedHookLoadPackage {

    private static final AtomicBoolean sServer = new AtomicBoolean();
    private static final AtomicBoolean sSysUi = new AtomicBoolean();
    private static final AtomicBoolean sLauncher = new AtomicBoolean();
    private static final AtomicBoolean sSettings = new AtomicBoolean();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || lpparam.packageName == null) return;
        String pkg = lpparam.packageName;
        if ("android".equals(pkg)) {
            if (sServer.compareAndSet(false, true)) SystemServerHook.init(lpparam);
            return;
        }
        if (!lpparam.isFirstApplication) return;
        switch (pkg) {
            case ConfigStore.PKG_SYSTEMUI:
                if (pkg.equals(lpparam.processName) && sSysUi.compareAndSet(false, true)) SystemUiHook.init(lpparam);
                break;
            case ConfigStore.PKG_LAUNCHER:
                if (pkg.equals(lpparam.processName) && sLauncher.compareAndSet(false, true)) LauncherHook.init(lpparam);
                break;
            case ConfigStore.PKG_SETTINGS:
                if (pkg.equals(lpparam.processName) && sSettings.compareAndSet(false, true)) SettingsHook.init(lpparam);
                break;
            case ColorOs13Symbols.PKG_GSA:
                GoogleCtsHook.init(lpparam);
                break;
            case AntigravityAppHook.PKG_ANTIGRAVITY:
                AntigravityAppHook.init(lpparam);
                break;
            default:
                break;
        }
    }
}
