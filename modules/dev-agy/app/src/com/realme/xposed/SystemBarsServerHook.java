package com.realme.xposed;

import android.graphics.Rect;
import android.text.TextUtils;
import android.view.WindowManager;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ReflectCache;
import com.realme.xposed.server.InsetsStripper;
import com.realme.xposed.server.ServerEnv;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Strips StatusBar/Cutout/NavBar insets and disables IME keyboard lift in system_server. */
final class SystemBarsServerHook {

    private static final int MASK_STATUS = 1, MASK_NAV = 2;
    private static final int TYPE_LAST_APP = 99, TYPE_STATUS_BAR = 2000, TYPE_INPUT_METHOD = 2011;
    private static final int TYPE_WALLPAPER = 2013, TYPE_NAVIGATION_BAR = 2019;
    private static final int TYPE_DISPLAY_OVERLAY = 2024, TYPE_NOTIFICATION_SHADE = 2040;
    private static final String EXTRA_LAYOUT_SAVED = "com.realme.layout_saved";

    private static volatile ConfigData sConfig = new ConfigData();
    private static volatile Object sDisplayPolicy, sWmService;

    private static volatile Field sWinAttrsField, sIpDisplayContentField, sDcCurrentFocusField;
    private static volatile Field sDpServiceField, sDpDisplayContentField;
    private static volatile Field sDfDisplayCutoutSafeField, sDfUnrestrictedField, sDfRotationField;
    private static volatile Field sImeWmsField, sImeRaiseField;
    private static volatile Method sWinGetDisplayContentMethod, sWinGetOwningPackageMethod;
    private static volatile Method sWinGetDisplayFramesMethod, sWinGetLayoutingAttrsMethod;
    private static volatile Method sDpGetTopFullscreenMethod, sIscNotifyInsetsChangedMethod;

    private static final class LayoutSavedState {
        WindowManager.LayoutParams attrs;
        int origCutoutMode;
        Rect cutoutSafeRect;
        final Rect origCutoutSafe = new Rect();
        boolean modifiedCutoutMode, modifiedCutoutSafe;
    }

    private SystemBarsServerHook() {}

    static void init(ClassLoader cl) {
        if (!InsetsStripper.init(cl)) return;
        Class<?> wsCls = ReflectCache.findClass(cl, "com.android.server.wm.WindowState");
        Class<?> dfCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayFrames");
        Class<?> dcCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayContent");
        Class<?> dpCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayPolicy");
        if (wsCls == null || dfCls == null || dcCls == null || dpCls == null) return;

        sWinAttrsField = ReflectCache.findField(wsCls, "mAttrs");
        sWinGetDisplayContentMethod = ReflectCache.findMethod(wsCls, "getDisplayContent");
        sWinGetOwningPackageMethod = ReflectCache.findMethod(wsCls, "getOwningPackage");
        sWinGetDisplayFramesMethod = ReflectCache.findMethod(wsCls, "getDisplayFrames", dfCls);
        sWinGetLayoutingAttrsMethod = ReflectCache.findMethod(wsCls, "getLayoutingAttrs", int.class);
        sDcCurrentFocusField = ReflectCache.findField(dcCls, "mCurrentFocus");
        sDpServiceField = ReflectCache.findField(dpCls, "mService");
        sDpDisplayContentField = ReflectCache.findField(dpCls, "mDisplayContent");
        sDpGetTopFullscreenMethod = ReflectCache.findMethod(dpCls, "getTopFullscreenOpaqueWindow");
        sDfDisplayCutoutSafeField = ReflectCache.findField(dfCls, "mDisplayCutoutSafe");
        sDfUnrestrictedField = ReflectCache.findField(dfCls, "mUnrestricted");
        sDfRotationField = ReflectCache.findField(dfCls, "mRotation");

        hookInsets(cl, wsCls);
        hookDisplayPolicy(cl, dpCls, wsCls, dfCls, dcCls);
        hookOplusImePosition(cl);
    }

    static void onConfigUpdated(ConfigData cfg) {
        if (cfg != null) {
            sConfig = cfg;
            requestTraversalAsync();
        }
    }

    private static void hookInsets(ClassLoader cl, Class<?> wsCls) {
        ReflectCache.hook(wsCls, "getInsetsState", boolean.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyBarHideRule()) return;
                Object attrsObj = ReflectCache.getObject(sWinAttrsField, param.thisObject);
                if (!(attrsObj instanceof WindowManager.LayoutParams)) return;
                Object dc = ReflectCache.invoke(sWinGetDisplayContentMethod, param.thisObject);
                int mask = resolveHideMask(cfg, param.thisObject, (WindowManager.LayoutParams) attrsObj, dc, ServerEnv.getDisplayPolicy(dc));
                if (mask == 0) return;
                Object orig = param.getResult();
                Object stripped = InsetsStripper.stripIfNeeded(orig, (mask & MASK_STATUS) != 0, (mask & MASK_NAV) != 0);
                if (stripped != orig) param.setResult(stripped);
            }
        });

        Class<?> ipCls = ReflectCache.findClass(cl, "com.android.server.wm.InsetsPolicy");
        if (ipCls == null) return;
        sIpDisplayContentField = ReflectCache.findField(ipCls, "mDisplayContent");
        ReflectCache.hook(ipCls, "getInsetsForWindowMetrics", WindowManager.LayoutParams.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyBarHideRule() || !(param.args[0] instanceof WindowManager.LayoutParams)) return;
                Object dc = ReflectCache.getObject(sIpDisplayContentField, param.thisObject);
                int mask = resolveHideMask(cfg, null, (WindowManager.LayoutParams) param.args[0], dc, ServerEnv.getDisplayPolicy(dc));
                if (mask == 0) return;
                Object orig = param.getResult();
                Object stripped = InsetsStripper.stripIfNeeded(orig, (mask & MASK_STATUS) != 0, (mask & MASK_NAV) != 0);
                if (stripped != orig) param.setResult(stripped);
            }
        });
    }

    private static void hookDisplayPolicy(ClassLoader cl, Class<?> dpCls, Class<?> wsCls, Class<?> dfCls, Class<?> dcCls) {
        ReflectCache.hookAllCtors(dpCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object dc = ReflectCache.getObject(sDpDisplayContentField, param.thisObject);
                if (ServerEnv.isDefaultDisplay(dc)) {
                    sDisplayPolicy = param.thisObject;
                    sWmService = ReflectCache.getObject(sDpServiceField, param.thisObject);
                }
            }
        });

        ReflectCache.hook(dpCls, "layoutWindowLw", wsCls, wsCls, dfCls, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyStatusHideRule() || param.args[0] == null || param.args[2] == null) return;
                Object df = ReflectCache.invoke(sWinGetDisplayFramesMethod, param.args[0], param.args[2]);
                if (df == null) return;
                Object attrsObj = ReflectCache.invoke(sWinGetLayoutingAttrsMethod, param.args[0], ReflectCache.getInt(sDfRotationField, df, 0));
                WindowManager.LayoutParams attrs = (attrsObj instanceof WindowManager.LayoutParams) ? (WindowManager.LayoutParams) attrsObj : null;
                Object dc = ReflectCache.getObject(sDpDisplayContentField, param.thisObject);
                if ((resolveHideMask(cfg, param.args[0], attrs, dc, param.thisObject) & MASK_STATUS) == 0) return;

                LayoutSavedState saved = null;
                if (attrs != null && attrs.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS) {
                    saved = new LayoutSavedState();
                    saved.attrs = attrs;
                    saved.origCutoutMode = attrs.layoutInDisplayCutoutMode;
                    attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                    saved.modifiedCutoutMode = true;
                }
                Object safeObj = ReflectCache.getObject(sDfDisplayCutoutSafeField, df);
                Object unresObj = ReflectCache.getObject(sDfUnrestrictedField, df);
                if (safeObj instanceof Rect && unresObj instanceof Rect && !safeObj.equals(unresObj)) {
                    if (saved == null) saved = new LayoutSavedState();
                    Rect cutoutSafe = (Rect) safeObj;
                    saved.cutoutSafeRect = cutoutSafe;
                    saved.origCutoutSafe.set(cutoutSafe);
                    cutoutSafe.set((Rect) unresObj);
                    saved.modifiedCutoutSafe = true;
                }
                if (saved != null) param.setObjectExtra(EXTRA_LAYOUT_SAVED, saved);
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object extra = param.getObjectExtra(EXTRA_LAYOUT_SAVED);
                if (!(extra instanceof LayoutSavedState)) return;
                param.setObjectExtra(EXTRA_LAYOUT_SAVED, null);
                LayoutSavedState saved = (LayoutSavedState) extra;
                if (saved.modifiedCutoutMode && saved.attrs != null) saved.attrs.layoutInDisplayCutoutMode = saved.origCutoutMode;
                if (saved.modifiedCutoutSafe && saved.cutoutSafeRect != null) saved.cutoutSafeRect.set(saved.origCutoutSafe);
            }
        });

        Class<?> dpExtCls = ReflectCache.findClassOptional(cl, "com.android.server.wm.DisplayPolicyExtImpl");
        if (dpExtCls == null) return;
        ReflectCache.hook(dpExtCls, "adjustCutoutModeForWinIfNeed", wsCls, dcCls, int.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyStatusHideRule()) return;
                Object win = param.args[0], dc = param.args[1];
                Object attrsObj = win != null ? ReflectCache.getObject(sWinAttrsField, win) : null;
                WindowManager.LayoutParams attrs = (attrsObj instanceof WindowManager.LayoutParams) ? (WindowManager.LayoutParams) attrsObj : null;
                if ((resolveHideMask(cfg, win, attrs, dc, ServerEnv.getDisplayPolicy(dc)) & MASK_STATUS) != 0) {
                    param.setResult(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS);
                }
            }
        });
        ReflectCache.hook(dpExtCls, "isNeedAdjustDisplayCutoutInsets", dcCls, wsCls, WindowManager.LayoutParams.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyStatusHideRule() || !(param.args[2] instanceof WindowManager.LayoutParams)) return;
                Object dc = param.args[0];
                if ((resolveHideMask(cfg, param.args[1], (WindowManager.LayoutParams) param.args[2], dc, ServerEnv.getDisplayPolicy(dc)) & MASK_STATUS) != 0) {
                    param.setResult(Boolean.FALSE);
                }
            }
        });
    }

    private static void hookOplusImePosition(ClassLoader cl) {
        Class<?> imeCls = ReflectCache.findClassOptional(cl, "com.android.server.wm.OplusInputMethodKeyboardPositionManager");
        if (imeCls == null) return;
        sImeWmsField = ReflectCache.findField(imeCls, "mWms");
        sImeRaiseField = ReflectCache.findField(imeCls, "mKeyboardRaise");
        ReflectCache.hook(imeCls, "updateInputMethodPaddingBottom", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.hasAnyNavHideRule()) return;
                Object wms = ReflectCache.getObject(sImeWmsField, param.thisObject);
                Object dc = ServerEnv.getDefaultDisplayContentLocked(wms);
                Object dp = ServerEnv.getDisplayPolicy(dc);
                if (!ServerEnv.isKeyguardShowing(dp) && cfg.shouldHideNavBar(getFocusedAppPackage(dc, dp))) {
                    ReflectCache.setBoolean(sImeRaiseField, param.thisObject, false);
                    param.setResult(Boolean.FALSE);
                }
            }
        });
    }

    private static int resolveHideMask(ConfigData cfg, Object win, WindowManager.LayoutParams attrs, Object dc, Object dp) {
        if (attrs == null) return 0;
        int type = attrs.type;
        if (type == TYPE_STATUS_BAR || type == TYPE_NAVIGATION_BAR || type == TYPE_NOTIFICATION_SHADE
                || type == TYPE_WALLPAPER || type == TYPE_DISPLAY_OVERLAY) return 0;
        if ((dc != null && !ServerEnv.isDefaultDisplay(dc)) || ServerEnv.isKeyguardShowing(dp)) return 0;
        if (type > TYPE_LAST_APP && attrs.getTitle() != null) {
            String title = attrs.getTitle().toString();
            if (title.contains("ScreenDecorOverlay") || title.contains("ColorSideGesture") || title.contains("NotificationShade")) {
                return 0;
            }
        }
        String pkg = null;
        if (type != TYPE_INPUT_METHOD && !(type > TYPE_LAST_APP && ConfigStore.PKG_SYSTEMUI.equals(attrs.packageName))) {
            pkg = attrs.packageName;
            if (TextUtils.isEmpty(pkg) && win != null) {
                Object own = ReflectCache.invoke(sWinGetOwningPackageMethod, win);
                if (own instanceof String) pkg = (String) own;
            }
        }
        if (TextUtils.isEmpty(pkg)) pkg = getFocusedAppPackage(dc, dp);
        return (cfg.shouldHideStatusBar(pkg) ? MASK_STATUS : 0) | (cfg.shouldHideNavBar(pkg) ? MASK_NAV : 0);
    }

    private static String getFocusedAppPackage(Object dc, Object dp) {
        if (dc != null) {
            Object win = ReflectCache.getObject(sDcCurrentFocusField, dc);
            Object pkg = win != null ? ReflectCache.invoke(sWinGetOwningPackageMethod, win) : null;
            if (pkg instanceof String && !((String) pkg).isEmpty() && !ConfigStore.PKG_SYSTEMUI.equals(pkg)) return (String) pkg;
        }
        if (dp != null) {
            Object top = ReflectCache.invoke(sDpGetTopFullscreenMethod, dp);
            Object pkg = top != null ? ReflectCache.invoke(sWinGetOwningPackageMethod, top) : null;
            if (pkg instanceof String) return (String) pkg;
        }
        return null;
    }

    private static void requestTraversalAsync() {
        Object dp = sDisplayPolicy, wms = sWmService;
        if (dp == null || wms == null) return;
        ServerEnv.postOnDisplayHandler(dp, () -> {
            Object dc = ReflectCache.getObject(sDpDisplayContentField, dp);
            if (dc == null) return;
            ServerEnv.withGlobalLock(wms, () -> {
                ServerEnv.setLayoutNeeded(dc);
                Object isc = ServerEnv.getInsetsStateController(dc);
                if (isc != null) {
                    Method notify = sIscNotifyInsetsChangedMethod;
                    if (notify == null) {
                        notify = ReflectCache.findMethodOptional(isc.getClass(), "notifyInsetsChanged");
                        sIscNotifyInsetsChangedMethod = notify;
                    }
                    ReflectCache.invoke(notify, isc);
                }
                ServerEnv.requestTraversal(wms);
            });
        });
    }
}
