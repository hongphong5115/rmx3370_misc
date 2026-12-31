package com.realme.xposed;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.config.ActionSpec;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ProcessConfigCache;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Coordinates com.android.systemui hooks:
 * corner swipe gestures, power/dock long-press assist dispatch, QS search button,
 * GT Mode tile long-press -> Battery Saver, native QR scanner -> GMS MLKit,
 * hidden system bars, and OnePlus red clock digit.
 */
public final class SystemUiHook {

    private static final long TRIGGER_DEBOUNCE_MS = 450L;
    private static final long GMS_QR_CACHE_TTL_MS = 30_000L;

    static final ProcessConfigCache CONFIG = new ProcessConfigCache("systemui");

    private static volatile WeakReference<Object> sNavBarHelperRef;
    private static volatile WeakReference<Object> sQsFooterImplRef;
    private static volatile long sLastLeftMs, sLastRightMs, sLastPowerMs, sLastDockMs;
    private static volatile long sGmsQrCheckedAtMs;
    private static volatile boolean sGmsQrCallableCached;

    private static volatile Field sNavBarContextField, sNavBarModeField, sNavBarAssistTouchField, sNavBarAssistAvailField;
    private static volatile Method sNavBarDispatchAssistMethod, sNavBarUpdateAssistMethod, sQuickStepIsGesturalMethod;
    private static volatile Field sAssistContextField, sTileContextField, sQrCtrlContextField, sQrTileCtrlField;
    private static volatile Method sFooterGetContextMethod, sQsFooterUpdateEverythingMethod, sQsFooterUpdateSearchBtnMethod;
    private static volatile Method sTileGetSpecMethod, sQrCtrlCameraAvailMethod;

    private SystemUiHook() {}

    static ConfigData getConfig(Context ctx) {
        if (!CONFIG.isStarted() && ctx != null) CONFIG.ensureStarted(ctx);
        return CONFIG.get();
    }

    public static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        CONFIG.addListener(SystemUiHook::dispatchConfigToSubhooks);
        CONFIG.bindToApplicationCreate();

        hookNavBarHelper(cl);
        hookAssistManager(cl);
        hookGlobalActionsAndQsHost(cl);
        hookQsSearchButton(cl);
        hookGtModeLongPress(cl);
        hookNativeQrCodeScanner(cl);
        SystemBarsUiHook.init(cl);
        ClockRedDigitUiHook.init(cl);
    }

    private static void dispatchConfigToSubhooks(ConfigData oldCfg, ConfigData newCfg) {
        if (newCfg == null) return;
        if (oldCfg == null || oldCfg.isAnyCornerEnabled() != newCfg.isAnyCornerEnabled()) {
            Object helper = sNavBarHelperRef != null ? sNavBarHelperRef.get() : null;
            if (helper != null && sNavBarUpdateAssistMethod != null) {
                SystemQuickActions.MAIN_HANDLER.post(() -> ReflectCache.invoke(sNavBarUpdateAssistMethod, helper));
            }
        }
        if (oldCfg == null || oldCfg.qsSearchEnabled != newCfg.qsSearchEnabled) {
            Object footer = sQsFooterImplRef != null ? sQsFooterImplRef.get() : null;
            if (footer != null) {
                SystemQuickActions.MAIN_HANDLER.post(() -> {
                    ReflectCache.invoke(sQsFooterUpdateEverythingMethod, footer);
                    ReflectCache.invoke(sQsFooterUpdateSearchBtnMethod, footer);
                });
            }
        }
        SystemBarsUiHook.onConfigUpdated(oldCfg, newCfg);
        ClockRedDigitUiHook.onConfigUpdated(oldCfg, newCfg);
    }

    private static void hookNavBarHelper(ClassLoader cl) {
        Class<?> cls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_NAV_BAR_HELPER);
        Class<?> qsc = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_QUICK_STEP_CONTRACT);
        if (cls == null || qsc == null) return;
        sNavBarContextField = ReflectCache.findField(cls, "mContext");
        sNavBarModeField = ReflectCache.findField(cls, "mNavBarMode");
        sNavBarAssistTouchField = ReflectCache.findField(cls, "mAssistantTouchGestureEnabled");
        sNavBarAssistAvailField = ReflectCache.findField(cls, "mAssistantAvailable");
        sNavBarDispatchAssistMethod = ReflectCache.findMethod(cls, "dispatchAssistantEventUpdate", boolean.class);
        sNavBarUpdateAssistMethod = ReflectCache.findMethod(cls, "updateAssistantAvailability");
        sQuickStepIsGesturalMethod = ReflectCache.findMethod(qsc, "isGesturalMode", int.class);

        ReflectCache.hookAllCtors(cls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                sNavBarHelperRef = new WeakReference<>(param.thisObject);
                Object rawCtx = ReflectCache.getObject(sNavBarContextField, param.thisObject);
                if (rawCtx instanceof Context) CONFIG.ensureStarted((Context) rawCtx);
            }
        });
        ReflectCache.hook(cls, "updateAssistantAvailability", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object rawCtx = ReflectCache.getObject(sNavBarContextField, param.thisObject);
                ConfigData cfg = getConfig(rawCtx instanceof Context ? (Context) rawCtx : null);
                int mode = ReflectCache.getInt(sNavBarModeField, param.thisObject, 0);
                boolean enable = Boolean.TRUE.equals(ReflectCache.invoke(sQuickStepIsGesturalMethod, null, mode))
                        && cfg.isAnyCornerEnabled();
                ReflectCache.setBoolean(sNavBarAssistTouchField, param.thisObject, enable);
                ReflectCache.setBoolean(sNavBarAssistAvailField, param.thisObject, enable);
                ReflectCache.invoke(sNavBarDispatchAssistMethod, param.thisObject, enable);
            }
        });
    }

    private static void hookAssistManager(ClassLoader cl) {
        Class<?> amCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_ASSIST_MANAGER);
        if (amCls == null) return;
        sAssistContextField = ReflectCache.findField(amCls, "mContext");
        ReflectCache.hook(amCls, "startAssist", Bundle.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Bundle bundle = (Bundle) param.args[0];
                if (bundle == null) return;
                boolean isPower = bundle.getBoolean(ConfigStore.HINT_POWER_LONG_PRESS, false);
                boolean isDock = !isPower && bundle.getBoolean(ConfigStore.HINT_DOCK_LONG_PRESS, false);
                boolean isCorner = !isPower && !isDock
                        && (bundle.getInt("invocation_type", 0) == 1 || bundle.containsKey(ConfigStore.EXTRA_CORNER_SIDE));
                if (!isPower && !isDock && !isCorner) return;

                Object rawCtx = ReflectCache.getObject(sAssistContextField, param.thisObject);
                Context ctx = (rawCtx instanceof Context) ? (Context) rawCtx : null;
                ConfigData cfg = getConfig(ctx);

                String actionSpec;
                long now = SystemClock.uptimeMillis();
                if (isPower) {
                    if (!cfg.powerLongPressEnabled) return;
                    if (now - sLastPowerMs < TRIGGER_DEBOUNCE_MS) { param.setResult(null); return; }
                    sLastPowerMs = now;
                    actionSpec = cfg.powerLongPressAction;
                } else if (isDock) {
                    param.setResult(null);
                    if (!cfg.dockSearchLongPressEnabled || now - sLastDockMs < TRIGGER_DEBOUNCE_MS) return;
                    sLastDockMs = now;
                    actionSpec = cfg.dockSearchLongPressAction;
                } else {
                    boolean left = ConfigStore.SIDE_LEFT.equals(bundle.getString(ConfigStore.EXTRA_CORNER_SIDE, ConfigStore.SIDE_RIGHT));
                    if (left ? !cfg.cornerLeftEnabled : !cfg.cornerRightEnabled) { param.setResult(null); return; }
                    if (now - (left ? sLastLeftMs : sLastRightMs) < TRIGGER_DEBOUNCE_MS) { param.setResult(null); return; }
                    if (left) sLastLeftMs = now; else sLastRightMs = now;
                    actionSpec = left ? cfg.cornerLeftAction : cfg.cornerRightAction;
                }

                if (ActionSpec.ACTION_GEMINI_FLOAT.equals(actionSpec)) {
                    if (isPower) ActionExecutor.wakeScreenIfNeeded(ctx);
                    if (SystemAssistActions.launchGeminiFloat(ctx, cl, param.thisObject, isDock ? null : bundle, !isDock)) {
                        param.setResult(null);
                    }
                    return;
                }
                ActionExecutor.execute(ctx, cl, actionSpec, param.thisObject);
                param.setResult(null);
            }
        });
    }

    private static void hookGlobalActionsAndQsHost(ClassLoader cl) {
        Class<?> gaCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_GLOBAL_ACTIONS_COMPONENT);
        if (gaCls != null) {
            ReflectCache.hookAllCtors(gaCls, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { ActionExecutor.setGlobalActionsComponent(p.thisObject); }
            });
        }
        Class<?> hostCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_QS_TILE_HOST);
        if (hostCls != null) {
            ReflectCache.hookAllCtors(hostCls, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { ActionExecutor.setQsTileHost(p.thisObject); }
            });
        }
    }

    private static void hookQsSearchButton(ClassLoader cl) {
        Class<?> helperCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_OPLUS_QS_GLOBAL_SEARCH_HELPER);
        if (helperCls != null) {
            XC_MethodHook showHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Context ctx = (param.args != null && param.args.length > 0 && param.args[0] instanceof Context)
                            ? (Context) param.args[0] : null;
                    if (getConfig(ctx).qsSearchEnabled) param.setResult(Boolean.TRUE);
                }
            };
            ReflectCache.hook(helperCls, "isSupportGlobalSearch", Context.class, showHook);
        }

        Class<?> footerImpl = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_OPLUS_QS_FOOTER_IMPL);
        if (footerImpl != null) {
            sQsFooterUpdateEverythingMethod = ReflectCache.findMethodOptional(footerImpl, "updateEverything");
            sQsFooterUpdateSearchBtnMethod = ReflectCache.findMethodOptional(footerImpl, "updateQsSearchButton");
            XC_MethodHook track = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.thisObject != null) sQsFooterImplRef = new WeakReference<>(p.thisObject);
                }
            };
            if (ReflectCache.findMethodOptional(footerImpl, "onFinishInflate") != null) ReflectCache.hook(footerImpl, "onFinishInflate", track);
            if (sQsFooterUpdateEverythingMethod != null) ReflectCache.hook(footerImpl, "updateEverything", track);
        }

        Class<?> footerCtrl = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_OPLUS_QS_FOOTER_CTRL);
        if (footerCtrl == null) return;
        sFooterGetContextMethod = ReflectCache.findMethod(footerCtrl, "getContext");
        ReflectCache.hook(footerCtrl, "startSearchActivity", Intent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object rawCtx = ReflectCache.invoke(sFooterGetContextMethod, param.thisObject);
                Context ctx = (rawCtx instanceof Context) ? (Context) rawCtx : null;
                ConfigData cfg = getConfig(ctx);
                if (!cfg.qsSearchEnabled) return;
                if (!TextUtils.isEmpty(cfg.qsSearchAction) && !ActionSpec.ACTION_NONE.equals(cfg.qsSearchAction)) {
                    ActionExecutor.executeFromQs(ctx, cl, cfg.qsSearchAction);
                }
                param.setResult(null);
            }
        });
    }

    private static void hookGtModeLongPress(ClassLoader cl) {
        Class<?> tileCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_QS_TILE_IMPL);
        if (tileCls == null) return;
        sTileContextField = ReflectCache.findField(tileCls, "mContext");
        sTileGetSpecMethod = ReflectCache.findMethod(tileCls, "getTileSpec");
        ReflectCache.hook(tileCls, "handleLongClick", View.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object rawCtx = ReflectCache.getObject(sTileContextField, param.thisObject);
                Context ctx = (rawCtx instanceof Context) ? (Context) rawCtx : null;
                if (!getConfig(ctx).gtLongPressBatterySaver) return;
                Object spec = ReflectCache.invoke(sTileGetSpecMethod, param.thisObject);
                if (spec instanceof String && ((String) spec).contains(ColorOs13Symbols.SYSUI_GT_MODE_TILE_CLS)) {
                    ActionExecutor.toggleBatterySaver(ctx, cl);
                    param.setResult(null);
                }
            }
        });
    }

    private static void hookNativeQrCodeScanner(ClassLoader cl) {
        Class<?> ctrlCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_QR_SCANNER_CTRL);
        if (ctrlCls != null) {
            sQrCtrlContextField = ReflectCache.findField(ctrlCls, "mContext");
            sQrCtrlCameraAvailMethod = ReflectCache.findMethod(ctrlCls, "isCameraAvailable");
            ReflectCache.hook(ctrlCls, "getDefaultScannerActivity", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Object rawCtx = ReflectCache.getObject(sQrCtrlContextField, param.thisObject);
                    if (isGmsQrScannerCallable(rawCtx instanceof Context ? (Context) rawCtx : null)) {
                        param.setResult(ConfigStore.GMS_QR_SCANNER_COMPONENT);
                    }
                }
            });
        }
        Class<?> tileCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_QR_SCANNER_TILE);
        if (tileCls != null) {
            sQrTileCtrlField = ReflectCache.findField(tileCls, "mQRCodeScannerController");
            ReflectCache.hook(tileCls, "isAvailable", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Object ctrl = ReflectCache.getObject(sQrTileCtrlField, param.thisObject);
                    Object avail = ctrl != null ? ReflectCache.invoke(sQrCtrlCameraAvailMethod, ctrl) : null;
                    if (avail instanceof Boolean) param.setResult(avail);
                }
            });
        }
    }

    private static boolean isGmsQrScannerCallable(Context ctx) {
        if (ctx == null) return false;
        long now = SystemClock.uptimeMillis();
        if (sGmsQrCheckedAtMs != 0L && (now - sGmsQrCheckedAtMs) < GMS_QR_CACHE_TTL_MS) return sGmsQrCallableCached;
        try {
            Intent i = new Intent().setComponent(new ComponentName(ConfigStore.PKG_GMS, ConfigStore.GMS_QR_SCANNER_ACTIVITY));
            List<?> list = ctx.getPackageManager().queryIntentActivities(i, ColorOs13Symbols.MATCH_GMS_QR_SCANNER_FLAGS);
            sGmsQrCallableCached = list != null && !list.isEmpty();
            sGmsQrCheckedAtMs = now;
            return sGmsQrCallableCached;
        } catch (RuntimeException e) {
            ReflectCache.logOnce("qr-gms-check", "isGmsQrScannerCallable err", e);
            return false;
        }
    }
}
