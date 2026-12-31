package com.realme.xposed;

import android.os.Build;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.util.concurrent.atomic.AtomicBoolean;

/** Unlocks native Google Circle to Search (Omni) inside GSA without modifying global props. */
public final class GoogleCtsHook {

    private static final AtomicBoolean sApplied = new AtomicBoolean(false);

    private GoogleCtsHook() {}

    public static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!sApplied.compareAndSet(false, true)) return;
        try {
            XposedHelpers.setStaticObjectField(Build.class, "MANUFACTURER", "Google");
            XposedHelpers.setStaticObjectField(Build.class, "BRAND", "google");
            XposedHelpers.setStaticObjectField(Build.class, "MODEL", "Pixel 9 Pro");
            XposedHelpers.setStaticObjectField(Build.class, "DEVICE", "caiman");
            Class<?> apmCls = ReflectCache.findClass(
                    lpparam != null ? lpparam.classLoader : null, ColorOs13Symbols.GSA_APP_PACKAGE_MANAGER);
            if (apmCls != null) {
                ReflectCache.hook(apmCls, "hasSystemFeature", String.class, int.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args == null || param.args.length < 2 || !(param.args[0] instanceof String)) return;
                        String f = (String) param.args[0];
                        if ((ColorOs13Symbols.FEATURE_CONTEXTUAL_SEARCH.equals(f)
                                || ColorOs13Symbols.FEATURE_GOOGLE_CONTEXTUAL_SEARCH.equals(f))
                                && (!(param.args[1] instanceof Integer) || (Integer) param.args[1] <= 0)) {
                            param.setResult(Boolean.TRUE);
                        }
                    }
                });
            }
        } catch (RuntimeException e) {
            ReflectCache.logOnce("google-cts", "GoogleCtsHook init error", e);
        }
    }
}
