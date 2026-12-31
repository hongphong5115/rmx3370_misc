package com.realme.xposed;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;

/** Hides StatusBar & NavigationBar visuals with 4-rotation touch-through in SystemUI. */
final class SystemBarsUiHook {

    private static final ThreadLocal<Boolean> sUpdatingStatusBar = new ThreadLocal<>();

    private static volatile ConfigData sConfig = new ConfigData();
    private static volatile boolean sStatusHiddenByHook, sStatusAlphaDeferred, sNavHiddenByHook;
    private static volatile WeakReference<Object> sStatusBarWindowCtrlRef, sNavigationBarRef;

    private static volatile Field sSbwcContextField, sSbwcLpField, sSbwcLpChangedField;
    private static volatile Field sSbwcIsAttachedField, sSbwcWindowManagerField, sSbwcWindowViewField;
    private static volatile Field sNavDisplayIdField, sNavFrameField, sNavBarViewField, sNavWindowManagerField;
    private static volatile Field sLpParamsForRotationField;

    private SystemBarsUiHook() {}

    static void init(ClassLoader cl) {
        sLpParamsForRotationField = ReflectCache.findFieldOptional(WindowManager.LayoutParams.class, "paramsForRotation");
        hookStatusBarWindow(cl);
        hookNavigationBar(cl);
        ForegroundAppTracker.init(cl, SystemBarsUiHook::applyAll);
        TopShadeDragController.init(cl,
                () -> !ForegroundAppTracker.isOnLockscreen() && sConfig.shouldHideStatusBar(ForegroundAppTracker.getTopPackage()),
                SystemBarsUiHook::shouldHideStatusBarNow);
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        sConfig = newCfg != null ? newCfg : new ConfigData();
        ForegroundAppTracker.requestRefreshAsync(SystemBarsUiHook::applyAll);
    }

    private static boolean shouldHideStatusBarNow() {
        return !ForegroundAppTracker.isOnLockscreen()
                && !ForegroundAppTracker.isStatusTransientShown()
                && sConfig.shouldHideStatusBar(ForegroundAppTracker.getTopPackage());
    }

    private static boolean shouldHideNavBarNow() {
        return !ForegroundAppTracker.isOnLockscreen()
                && !ForegroundAppTracker.isNavTransientShown()
                && sConfig.shouldHideNavBar(ForegroundAppTracker.getTopPackage());
    }

    private static boolean shouldDeferStatusBarHide() {
        return !sStatusHiddenByHook
                && (ForegroundAppTracker.isShadeExpanded() || !TopShadeDragController.isPanelFullyCollapsed());
    }

    private static void hookStatusBarWindow(ClassLoader cl) {
        Class<?> sbwcCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_STATUS_BAR_WINDOW_CTRL);
        Class<?> stateCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_STATUS_BAR_WINDOW_STATE);
        if (sbwcCls == null || stateCls == null) return;
        sSbwcContextField = ReflectCache.findField(sbwcCls, "mContext");
        sSbwcLpField = ReflectCache.findField(sbwcCls, "mLp");
        sSbwcLpChangedField = ReflectCache.findField(sbwcCls, "mLpChanged");
        sSbwcIsAttachedField = ReflectCache.findField(sbwcCls, "mIsAttached");
        sSbwcWindowManagerField = ReflectCache.findField(sbwcCls, "mWindowManager");
        sSbwcWindowViewField = ReflectCache.findField(sbwcCls, "mStatusBarWindowView");

        ReflectCache.hook(sbwcCls, "attach", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                sStatusBarWindowCtrlRef = new WeakReference<>(p.thisObject);
                Object rawCtx = ReflectCache.getObject(sSbwcContextField, p.thisObject);
                if (rawCtx instanceof Context) sConfig = SystemUiHook.getConfig((Context) rawCtx);
                applyStatusBar();
            }
        });

        ReflectCache.hook(sbwcCls, "apply", stateCls, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                sStatusBarWindowCtrlRef = new WeakReference<>(p.thisObject);
                if (Boolean.TRUE.equals(sUpdatingStatusBar.get())) return;
                boolean hide = shouldHideStatusBarNow();
                if (!hide && !sStatusHiddenByHook && !sStatusAlphaDeferred) return;
                if (hide && shouldDeferStatusBarHide()) return;
                Object rawLp = ReflectCache.getObject(sSbwcLpChangedField, p.thisObject);
                if (rawLp instanceof WindowManager.LayoutParams) applyNotTouchable((WindowManager.LayoutParams) rawLp, hide);
            }

            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (Boolean.TRUE.equals(sUpdatingStatusBar.get())) return;
                boolean hide = shouldHideStatusBarNow();
                if (!hide && !sStatusHiddenByHook && !sStatusAlphaDeferred) return;
                Object rawView = ReflectCache.getObject(sSbwcWindowViewField, p.thisObject);
                if (hide && shouldDeferStatusBarHide()) {
                    if (rawView instanceof View) {
                        if (((View) rawView).getAlpha() != 0f) ((View) rawView).setAlpha(0f);
                        sStatusAlphaDeferred = true;
                    }
                    return;
                }
                if (rawView instanceof View) setBarHiddenVisual((View) rawView, hide);
                sStatusAlphaDeferred = false;
                sStatusHiddenByHook = hide;
            }
        });
    }

    private static void hookNavigationBar(ClassLoader cl) {
        Class<?> navCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_NAVIGATION_BAR);
        if (navCls == null) return;
        sNavDisplayIdField = ReflectCache.findFieldOptional(navCls, "mDisplayId");
        sNavFrameField = ReflectCache.findField(navCls, "mFrame");
        sNavBarViewField = ReflectCache.findField(navCls, "mNavigationBarView");
        sNavWindowManagerField = ReflectCache.findField(navCls, "mWindowManager");

        ReflectCache.hook(navCls, "getBarLayoutParams", int.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!isPrimaryNavBar(p.thisObject)) return;
                sNavigationBarRef = new WeakReference<>(p.thisObject);
                boolean hide = shouldHideNavBarNow();
                if ((hide || sNavHiddenByHook) && p.getResult() instanceof WindowManager.LayoutParams) {
                    applyNotTouchable((WindowManager.LayoutParams) p.getResult(), hide);
                }
            }
        });

        XC_MethodHook reapplyNav = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!isPrimaryNavBar(p.thisObject)) return;
                sNavigationBarRef = new WeakReference<>(p.thisObject);
                applyNavBar();
            }
        };
        ReflectCache.hook(navCls, "onViewAttachedToWindow", View.class, reapplyNav);
        ReflectCache.hook(navCls, "onConfigurationChanged", Configuration.class, reapplyNav);

        Class<?> oplusNav = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_OPLUS_NAV_BAR_VIEW);
        if (oplusNav != null) {
            ReflectCache.hook(oplusNav, "updateViewVisible", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    applyNavBar();
                }
            });
        }
    }

    private static boolean isPrimaryNavBar(Object nb) {
        return nb != null && (sNavDisplayIdField == null
                || ReflectCache.getInt(sNavDisplayIdField, nb, Display.DEFAULT_DISPLAY) == Display.DEFAULT_DISPLAY);
    }

    private static void applyAll() {
        applyStatusBar();
        applyNavBar();
        TopShadeDragController.syncMonitorState();
    }

    private static void setBarHiddenVisual(View v, boolean hide) {
        if (v == null) return;
        int vis = hide ? View.INVISIBLE : View.VISIBLE;
        if (v.getVisibility() != vis) v.setVisibility(vis);
        float alpha = hide ? 0f : 1f;
        if (v.getAlpha() != alpha) v.setAlpha(alpha);
    }

    private static void applyStatusBar() {
        Object ctrl = sStatusBarWindowCtrlRef != null ? sStatusBarWindowCtrlRef.get() : null;
        if (ctrl == null) return;
        boolean hide = shouldHideStatusBarNow();
        if (!hide && !sStatusHiddenByHook && !sStatusAlphaDeferred) return;
        sUpdatingStatusBar.set(Boolean.TRUE);
        try {
            Object rawView = ReflectCache.getObject(sSbwcWindowViewField, ctrl);
            ViewGroup sbView = (rawView instanceof ViewGroup) ? (ViewGroup) rawView : null;
            if (hide && shouldDeferStatusBarHide()) {
                if (sbView != null) {
                    if (sbView.getAlpha() != 0f) sbView.setAlpha(0f);
                    sStatusAlphaDeferred = true;
                }
                return;
            }
            setBarHiddenVisual(sbView, hide);
            sStatusAlphaDeferred = false;
            Object rawLp = ReflectCache.getObject(sSbwcLpField, ctrl);
            Object rawLpCh = ReflectCache.getObject(sSbwcLpChangedField, ctrl);
            Object rawWm = ReflectCache.getObject(sSbwcWindowManagerField, ctrl);
            WindowManager.LayoutParams lp = (rawLp instanceof WindowManager.LayoutParams) ? (WindowManager.LayoutParams) rawLp : null;
            WindowManager.LayoutParams lpCh = (rawLpCh instanceof WindowManager.LayoutParams) ? (WindowManager.LayoutParams) rawLpCh : null;
            boolean changed = applyNotTouchable(lpCh, hide) | applyNotTouchable(lp, hide);
            if (ReflectCache.getBoolean(sSbwcIsAttachedField, ctrl, false) && changed
                    && rawWm instanceof WindowManager && sbView != null && lp != null) {
                ((WindowManager) rawWm).updateViewLayout(sbView, lp);
            }
            sStatusHiddenByHook = hide;
        } catch (RuntimeException e) {
            ReflectCache.logOnce("bars-apply-sb", "applyStatusBar err", e);
        } finally {
            sUpdatingStatusBar.remove();
        }
    }

    private static void applyNavBar() {
        Object nb = sNavigationBarRef != null ? sNavigationBarRef.get() : null;
        if (nb == null) return;
        boolean hide = shouldHideNavBarNow();
        if (!hide && !sNavHiddenByHook) return;
        try {
            Object rf = ReflectCache.getObject(sNavFrameField, nb), rv = ReflectCache.getObject(sNavBarViewField, nb);
            View frame = (rf instanceof View) ? (View) rf : null;
            setBarHiddenVisual(frame, hide);
            setBarHiddenVisual((rv instanceof View) ? (View) rv : null, hide);
            if (frame != null && frame.isAttachedToWindow()) {
                Object rawWm = ReflectCache.getObject(sNavWindowManagerField, nb);
                if (frame.getLayoutParams() instanceof WindowManager.LayoutParams && rawWm instanceof WindowManager) {
                    WindowManager.LayoutParams lp = (WindowManager.LayoutParams) frame.getLayoutParams();
                    if (applyNotTouchable(lp, hide)) ((WindowManager) rawWm).updateViewLayout(frame, lp);
                }
            }
            sNavHiddenByHook = hide;
        } catch (RuntimeException e) {
            ReflectCache.logOnce("bars-apply-nb", "applyNavBar err", e);
        }
    }

    private static boolean applyNotTouchable(WindowManager.LayoutParams lp, boolean notTouchable) {
        if (lp == null) return false;
        boolean changed = updateFlags(lp, notTouchable);
        Object rawSubs = ReflectCache.getObject(sLpParamsForRotationField, lp);
        if (rawSubs instanceof WindowManager.LayoutParams[]) {
            for (WindowManager.LayoutParams sub : (WindowManager.LayoutParams[]) rawSubs) {
                if (sub != null) changed |= updateFlags(sub, notTouchable);
            }
        }
        return changed;
    }

    private static boolean updateFlags(WindowManager.LayoutParams lp, boolean notTouchable) {
        int after = notTouchable ? (lp.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                : (lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        if (lp.flags == after) return false;
        lp.flags = after;
        return true;
    }
}
