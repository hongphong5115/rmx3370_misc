package com.realme.xposed;

import android.os.Bundle;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Method;

/** Unlimited floating windows and force-all-apps Split-Screen & Floating Window for EX01. */
public final class WindowMultiTaskHook {

    private static volatile ConfigData sConfig = new ConfigData();
    private static volatile Method sSplitSafeCenterMethod;

    private WindowMultiTaskHook() {}

    public static void onConfigUpdated(ConfigData cfg) {
        if (cfg != null) sConfig = cfg;
    }

    public static void init(ClassLoader cl) {
        Class<?> taskCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_TASK);

        Class<?> zoomSvc = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_OPLUS_ZOOM_WIN_SVC);
        if (zoomSvc != null && taskCls != null) {
            ReflectCache.hook(zoomSvc, "moveAllZoomTaskToBack", taskCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (sConfig.unlimitedFloatingWindows && param.args[0] != null) param.setResult(null);
                }
            });
        }

        Class<?> rusMgr = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_OPLUS_ZOOM_RUS_MGR);
        Class<?> rusCfg = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_OPLUS_ZOOM_RUS_CFG);
        if (rusMgr != null && rusCfg != null) {
            ReflectCache.hook(rusMgr, "isSupportZoomModeWithPolicyLocked", String.class, int.class, rusCfg,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            ConfigData cfg = sConfig;
                            if ((cfg.forceAllAppsMultiWindow || cfg.unlimitedFloatingWindows)
                                    && !Boolean.TRUE.equals(param.getResult())
                                    && param.args[0] instanceof String
                                    && ConfigData.isForceMultiWindowEligibleTarget((String) param.args[0])) {
                                param.setResult(Boolean.TRUE);
                            }
                        }
                    });
        }

        Class<?> zoomCfg = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_OPLUS_ZOOM_WIN_CFG);
        if (zoomCfg != null) {
            ReflectCache.hook(zoomCfg, "isSupportZoomMode", String.class, int.class, String.class, Bundle.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (sConfig.forceAllAppsMultiWindow
                                    && param.args[0] instanceof String
                                    && ConfigData.isForceMultiWindowEligibleTarget((String) param.args[0])) {
                                param.setResult(Boolean.TRUE);
                            }
                        }
                    });
        }

        Class<?> splitSvc = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_OPLUS_SPLIT_SCREEN_SVC);
        if (splitSvc != null && taskCls != null) {
            sSplitSafeCenterMethod = ReflectCache.findMethod(splitSvc, "isSafeSenterUI", String.class);
            ReflectCache.hook(splitSvc, "supportsSplitScreenByVendorPolicy", String.class, String.class, boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!sConfig.forceAllAppsMultiWindow || !(param.args[0] instanceof String)) return;
                            if (!ConfigData.isForceMultiWindowEligibleTarget((String) param.args[0])) return;
                            String act = (param.args[1] instanceof String) ? (String) param.args[1] : "";
                            if (sSplitSafeCenterMethod != null
                                    && Boolean.TRUE.equals(ReflectCache.invoke(sSplitSafeCenterMethod, param.thisObject, act))) {
                                return;
                            }
                            param.setResult(Boolean.TRUE);
                        }
                    });
            ReflectCache.hook(splitSvc, "isInForbidActivityList", taskCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (sConfig.forceAllAppsMultiWindow) param.setResult(Boolean.FALSE);
                }
            });
            ReflectCache.hook(splitSvc, "supportsSplitScreenWindowingMode", taskCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (sConfig.forceAllAppsMultiWindow) param.setResult(Boolean.TRUE);
                }
            });
        }
    }
}
