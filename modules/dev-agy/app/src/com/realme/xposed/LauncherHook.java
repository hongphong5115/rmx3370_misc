package com.realme.xposed;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.PointF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.config.BarPolicy;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import com.realme.config.RotationPolicy;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ProcessConfigCache;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Coordinates com.android.launcher hooks (corner side, dock long-press IPC, mistouch guard, sub-hooks). */
public final class LauncherHook {

    private static final String CLS_MISTOUCH_TRACKER = "com.oplus.quickstep.mistouch.MistouchTracker";
    private static final String CLS_MISTOUCH_SIDE = "com.oplus.quickstep.mistouch.interceptor.MistouchSwipeSideInterceptor";
    private static final int SYSUI_STATE_NAV_BAR_HIDDEN = 0x2;
    private static final int SYSUI_STATE_ALLOW_GESTURE_IGNORING_BAR_VISIBILITY = 0x20000;
    private static final long FULLSCREEN_TRANSIENT_GRACE_MS = 4500L;

    static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final ProcessConfigCache CONFIG = new ProcessConfigCache("Launcher");
    private static final ThreadLocal<String> PENDING_CORNER_SIDE = new ThreadLocal<>();
    private static final ThreadLocal<Object> CURRENT_INPUT_PROXY = new ThreadLocal<>();

    private static volatile Field sAssistantDownPosField, sAssistantContextField;
    private static volatile Field sDeviceSysUiFlagsField;
    private static volatile Field sRvActivityField, sRvOrientStateField, sSmActivityField;
    private static volatile Field sProxyInputConsumerField, sOverviewTargetField, sSottOrientRectField;
    private static volatile Class<?> sOverviewInputConsumerCls;
    private static volatile Method sRosGetOrientHandlerMethod, sLauncherGetRotHelperMethod, sRotHelperForceNotifyMethod;
    private static volatile Method sOrientRectGetRotMethod;
    private static volatile Object sHandlerPortrait, sStateOverview, sStateOverviewModal, sStateOverviewSplit, sStateQuickSwitch;
    private static volatile boolean sLastRecentsHandlerLandscape, sInOverviewRecentsState, sLandscapeRecentsActive;
    private static volatile WeakReference<Activity> sLauncherActivityRef;
    private static volatile Method sGetRotationTouchHelperMethod, sIsTaskListFrozenMethod;
    private static volatile Class<?> sSystemUiProxyCls;
    private static volatile WeakReference<Object> sSystemUiProxyRef;
    private static volatile Method sProxyStartAssistMethod;
    private static volatile Method sAmwGetInstanceMethod, sAmwGetRunningTaskMethod;
    private static volatile Object sAmw;
    private static volatile String sCachedTopPkg;
    private static volatile long sCachedTopPkgAtMs, sLastFullscreenSwipeBlockedAtMs;

    private LauncherHook() {}

    public static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        LauncherReflect.init(cl);

        CONFIG.addListener((oldCfg, newCfg) -> {
            sCachedTopPkgAtMs = 0L;
            LauncherClockWidgetHook.onConfigUpdated(oldCfg, newCfg);
            LauncherBottomSearchHook.onConfigUpdated(oldCfg, newCfg);
            LauncherPageGapHook.onConfigUpdated(oldCfg, newCfg);
        });
        CONFIG.bindToApplicationCreate();

        hookCornerAssistantAndProxy(cl);
        hookMistouchBarFlashGuard(cl);
        hookRecentsRotation180(cl);
        hookInputConsumerProxyRotation180(cl);
        LauncherClockWidgetHook.init();
        LauncherBottomSearchHook.init();
        LauncherPageGapHook.init(cl);
    }

    static ConfigData currentConfig() { return CONFIG.get(); }
    static void ensureConfigStarted(Context ctx) { CONFIG.ensureStarted(ctx); }
    static void postMain(Runnable r) { if (r != null) MAIN_HANDLER.post(r); }

    /** Routes dock search long-press over SystemUiProxy's authenticated Binder to SystemUI's AssistManager. */
    static void triggerDockLongPress(Context ctx) {
        Object proxy = sSystemUiProxyRef != null ? sSystemUiProxyRef.get() : null;
        if (proxy == null && sSystemUiProxyCls != null && ctx != null) {
            Object inst = ReflectCache.getStaticObject(ReflectCache.findFieldOptional(sSystemUiProxyCls, "INSTANCE"));
            if (inst != null) {
                Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
                proxy = ReflectCache.invoke(ReflectCache.findMethodOptional(inst.getClass(), "get", Context.class), inst, appCtx);
            }
        }
        if (proxy != null && sProxyStartAssistMethod != null) {
            Bundle b = new Bundle();
            b.putBoolean(ConfigStore.HINT_DOCK_LONG_PRESS, true);
            ReflectCache.invoke(sProxyStartAssistMethod, proxy, b);
        }
    }

    private static void hookCornerAssistantAndProxy(ClassLoader cl) {
        Class<?> assistantCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_ASSISTANT_INPUT_CONSUMER);
        if (assistantCls != null) {
            sAssistantDownPosField = ReflectCache.findField(assistantCls, "mDownPos");
            sAssistantContextField = ReflectCache.findField(assistantCls, "mContext");
            ReflectCache.hook(assistantCls, "startAssistantInternal", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    Object down = ReflectCache.getObject(sAssistantDownPosField, p.thisObject);
                    Object ctxObj = ReflectCache.getObject(sAssistantContextField, p.thisObject);
                    if (down instanceof PointF && ctxObj instanceof Context) {
                        int w = resolveDisplayWidth((Context) ctxObj);
                        PENDING_CORNER_SIDE.set(((PointF) down).x < (w * 0.5f) ? ConfigStore.SIDE_LEFT : ConfigStore.SIDE_RIGHT);
                    }
                }
                @Override protected void afterHookedMethod(MethodHookParam p) { PENDING_CORNER_SIDE.remove(); }
            });
        }

        Class<?> proxyCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_SYSTEM_UI_PROXY);
        if (proxyCls == null) return;
        sSystemUiProxyCls = proxyCls;
        sProxyStartAssistMethod = ReflectCache.findMethod(proxyCls, "startAssistant", Bundle.class);
        ReflectCache.hookAllCtors(proxyCls, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { sSystemUiProxyRef = new WeakReference<>(p.thisObject); }
        });
        ReflectCache.hook(proxyCls, "startAssistant", Bundle.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                sSystemUiProxyRef = new WeakReference<>(p.thisObject);
                String side = PENDING_CORNER_SIDE.get();
                if (side != null && p.args != null && p.args.length > 0 && p.args[0] instanceof Bundle) {
                    ((Bundle) p.args[0]).putString(ConfigStore.EXTRA_CORNER_SIDE, side);
                }
            }
        });
    }

    private static int resolveDisplayWidth(Context ctx) {
        try {
            WindowManager wm = ctx.getSystemService(WindowManager.class);
            if (wm != null) {
                int w = wm.getMaximumWindowMetrics().getBounds().width();
                if (w > 0) return w;
            }
        } catch (RuntimeException e) { ReflectCache.logOnce("launcher:width", "getMaximumWindowMetrics err", e); }
        return ctx.getResources().getDisplayMetrics().widthPixels;
    }

    private static void hookMistouchBarFlashGuard(ClassLoader cl) {
        Class<?> amwCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_ACTIVITY_MANAGER_WRAPPER);
        if (amwCls != null) {
            sAmwGetInstanceMethod = ReflectCache.findMethod(amwCls, "getInstance");
            sAmwGetRunningTaskMethod = ReflectCache.findMethod(amwCls, "getRunningTask");
        }
        Class<?> deviceStateCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_RECENTS_DEVICE_STATE);
        if (deviceStateCls != null) {
            sDeviceSysUiFlagsField = ReflectCache.findField(deviceStateCls, "mSystemUiStateFlags");
            sGetRotationTouchHelperMethod = ReflectCache.findMethodOptional(deviceStateCls, "getMRotationTouchHelper");
            ReflectCache.hook(deviceStateCls, "canStartSystemGesture", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!Boolean.TRUE.equals(p.getResult()) || !isNavBarHiddenForTopApp()) return;
                    int flags = ReflectCache.getInt(sDeviceSysUiFlagsField, p.thisObject, 0);
                    boolean navHidden = (flags & SYSUI_STATE_NAV_BAR_HIDDEN) != 0;
                    boolean ignoreBarVis = (flags & SYSUI_STATE_ALLOW_GESTURE_IGNORING_BAR_VISIBILITY) != 0;
                    if (navHidden && !ignoreBarVis && !isTaskListFrozen(p.thisObject)) {
                        sLastFullscreenSwipeBlockedAtMs = SystemClock.uptimeMillis();
                        p.setResult(Boolean.FALSE);
                    }
                }
            });
        }

        Class<?> tracker = ReflectCache.findClassOptional(cl, CLS_MISTOUCH_TRACKER);
        if (tracker != null) {
            ReflectCache.hook(tracker, "changeBarVisiablity", boolean.class, boolean.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length > 0 && Boolean.TRUE.equals(p.args[0]) && isNavBarHiddenForTopApp()) {
                        p.setResult(null);
                    }
                }
            });
        }
        Class<?> sideInt = ReflectCache.findClassOptional(cl, CLS_MISTOUCH_SIDE);
        if (sideInt != null) {
            ReflectCache.hook(sideInt, "showBarWhenEnterGame", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (isNavBarHiddenForTopApp()) p.setResult(null);
                }
            });
            ReflectCache.hook(sideInt, "interceptDownEvent", float.class, float.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    long blockedAt = sLastFullscreenSwipeBlockedAtMs;
                    if (blockedAt > 0L
                            && (SystemClock.uptimeMillis() - blockedAt) < FULLSCREEN_TRANSIENT_GRACE_MS
                            && isNavBarHiddenForTopApp()) {
                        p.setResult(Boolean.FALSE);
                    }
                }
            });
        }
    }

    /**
     * Keeps OplusLauncher at ROTATION_0 (SCREEN_ORIENTATION_PORTRAIT) only while Overview/Recents
     * is displaying a landscape app (LANDSCAPE/SEASCAPE handler), then restores NOSENSOR on Home
     * so 180-degree Home and portrait Recents continue to work natively.
     */
    private static void hookRecentsRotation180(ClassLoader cl) {
        Class<?> rvCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_RECENTS_VIEW);
        Class<?> rosCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_RECENTS_ORIENTED_STATE);
        Class<?> pohCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_PAGED_ORIENTATION_HANDLER);
        Class<?> smCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_STATE_MANAGER);
        Class<?> bsCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_BASE_STATE);
        Class<?> lsCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_STATE);
        Class<?> rhCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_ROTATION_HELPER);
        Class<?> rhExtCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_ROTATION_HELPER_EXT_OPLUS);
        if (rvCls == null || rosCls == null || pohCls == null || smCls == null
                || bsCls == null || lsCls == null || rhCls == null || rhExtCls == null) return;

        sRvActivityField = ReflectCache.findField(rvCls, "mActivity");
        sRvOrientStateField = ReflectCache.findField(rvCls, "mOrientationState");
        sSmActivityField = ReflectCache.findField(smCls, "mActivity");
        sRosGetOrientHandlerMethod = ReflectCache.findMethod(rosCls, "getOrientationHandler");
        sLauncherGetRotHelperMethod = ReflectCache.findMethodOptional(LauncherReflect.sLauncherCls, "getRotationHelper");
        sRotHelperForceNotifyMethod = ReflectCache.findMethodOptional(rhCls, "forceNotifyChange");
        sHandlerPortrait = ReflectCache.getStaticObject(ReflectCache.findField(pohCls, "PORTRAIT"));
        sStateOverview = ReflectCache.getStaticObject(ReflectCache.findField(lsCls, "OVERVIEW"));
        sStateOverviewModal = ReflectCache.getStaticObject(ReflectCache.findFieldOptional(lsCls, "OVERVIEW_MODAL_TASK"));
        sStateOverviewSplit = ReflectCache.getStaticObject(ReflectCache.findFieldOptional(lsCls, "OVERVIEW_SPLIT_SELECT"));
        sStateQuickSwitch = ReflectCache.getStaticObject(ReflectCache.findFieldOptional(lsCls, "QUICK_SWITCH"));
        if (sRvActivityField == null || sRvOrientStateField == null || sSmActivityField == null
                || sRosGetOrientHandlerMethod == null || sHandlerPortrait == null || sStateOverview == null) return;

        ReflectCache.hook(rvCls, "updateOrientationHandler", boolean.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object state = ReflectCache.getObject(sRvOrientStateField, p.thisObject);
                Object handler = state != null ? ReflectCache.invoke(sRosGetOrientHandlerMethod, state) : null;
                sLastRecentsHandlerLandscape = (handler != null && handler != sHandlerPortrait);
                syncLandscapeRecentsOrientation(ReflectCache.getObject(sRvActivityField, p.thisObject));
            }
        });

        ReflectCache.hook(smCls, "onStateTransitionStart", bsCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object targetState = (p.args != null && p.args.length > 0) ? p.args[0] : null;
                boolean inOverview = isOverviewRecentsState(targetState);
                sInOverviewRecentsState = inOverview;
                if (!inOverview) sLastRecentsHandlerLandscape = false;
                syncLandscapeRecentsOrientation(ReflectCache.getObject(sSmActivityField, p.thisObject));
            }
        });

        if (LauncherReflect.sLauncherCls != null) {
            ReflectCache.hook(LauncherReflect.sLauncherCls, "onStop", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    sInOverviewRecentsState = false;
                    sLastRecentsHandlerLandscape = false;
                    syncLandscapeRecentsOrientation(p.thisObject);
                }
            });
        }

        ReflectCache.hook(rhExtCls, "onNotifyChange", int.class, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (!sLandscapeRecentsActive || p.args == null || !(p.args[0] instanceof Integer)) return;
                ConfigData cfg = CONFIG.get();
                if (cfg == null || !cfg.rotationSuggestion180 || !cfg.shouldAllowLauncher180("com.android.launcher")) return;
                int flags = (Integer) p.args[0];
                if (flags == ActivityInfo.SCREEN_ORIENTATION_NOSENSOR || flags == ActivityInfo.SCREEN_ORIENTATION_LOCKED) {
                    p.args[0] = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
                }
            }
        });
    }

    /**
     * Prevents QuickStep's InputConsumerProxy from rotating recents_animation_input_consumer
     * touches by 180 degrees during ROTATION_180 app-exit animations when Launcher itself is at
     * ROTATION_180 (stock AbsSwipeUpHandler supplies targetRotation=0 on phones).
     */
    private static void hookInputConsumerProxyRotation180(ClassLoader cl) {
        Class<?> proxyCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_INPUT_CONSUMER_PROXY);
        Class<?> overviewCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_OVERVIEW_INPUT_CONSUMER);
        Class<?> sottCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_SIMPLE_ORIENT_TRANSFORMER);
        Class<?> rectCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_ORIENTATION_RECT_F);
        if (proxyCls == null || overviewCls == null || sottCls == null || rectCls == null) return;

        sOverviewInputConsumerCls = overviewCls;
        sProxyInputConsumerField = ReflectCache.findField(proxyCls, "mInputConsumer");
        sOverviewTargetField = ReflectCache.findField(overviewCls, "mTarget");
        sSottOrientRectField = ReflectCache.findField(sottCls, "mOrientationRectF");
        sOrientRectGetRotMethod = ReflectCache.findMethod(rectCls, "getRotation");
        if (sProxyInputConsumerField == null || sOverviewTargetField == null
                || sSottOrientRectField == null || sOrientRectGetRotMethod == null) return;

        XC_MethodHook proxyScopeHook = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) { CURRENT_INPUT_PROXY.set(p.thisObject); }
            @Override protected void afterHookedMethod(MethodHookParam p) { CURRENT_INPUT_PROXY.remove(); }
        };
        ReflectCache.hook(proxyCls, "onInputConsumerMotionEvent", MotionEvent.class, proxyScopeHook);
        ReflectCache.hook(proxyCls, "onInputConsumerHoverEvent", MotionEvent.class, proxyScopeHook);

        ReflectCache.hook(sottCls, "transform", MotionEvent.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args == null || p.args.length < 2 || !(p.args[1] instanceof Integer)) return;
                int reqRot = (Integer) p.args[1];
                if (reqRot != 0) return;
                ConfigData cfg = CONFIG.get();
                if (cfg == null || !cfg.rotationSuggestion180 || !cfg.shouldAllowLauncher180("com.android.launcher")) return;
                Object rect = ReflectCache.getObject(sSottOrientRectField, p.thisObject);
                Object curRotObj = rect != null ? ReflectCache.invoke(sOrientRectGetRotMethod, rect) : null;
                if (!(curRotObj instanceof Integer)) return;
                int launcherRot = resolveActiveLauncherDisplayRotation(CURRENT_INPUT_PROXY.get());
                int fixed = RotationPolicy.resolveInputConsumerTargetRotation(reqRot, launcherRot, (Integer) curRotObj);
                if (fixed != reqRot) p.args[1] = fixed;
            }
        });
    }

    private static int resolveActiveLauncherDisplayRotation(Object proxy) {
        if (proxy != null && sProxyInputConsumerField != null && sOverviewTargetField != null
                && sOverviewInputConsumerCls != null) {
            Object ic = ReflectCache.getObject(sProxyInputConsumerField, proxy);
            Object target = sOverviewInputConsumerCls.isInstance(ic)
                    ? ReflectCache.getObject(sOverviewTargetField, ic) : null;
            if (target instanceof View) {
                Display d = ((View) target).getDisplay();
                if (d != null) return d.getRotation();
            }
        }
        Activity act = sLauncherActivityRef != null ? sLauncherActivityRef.get() : null;
        if (act != null) {
            Display d = act.getDisplay();
            if (d != null) return d.getRotation();
        }
        return -1;
    }

    private static boolean isOverviewRecentsState(Object state) {
        return state != null && (state == sStateOverview
                || state == sStateOverviewModal
                || state == sStateOverviewSplit
                || state == sStateQuickSwitch);
    }

    private static void syncLandscapeRecentsOrientation(Object launcher) {
        if (launcher instanceof Activity) {
            sLauncherActivityRef = new WeakReference<>((Activity) launcher);
        }
        boolean active = sLastRecentsHandlerLandscape && sInOverviewRecentsState;
        if (active == sLandscapeRecentsActive) return;
        sLandscapeRecentsActive = active;
        if (launcher == null || sLauncherGetRotHelperMethod == null || sRotHelperForceNotifyMethod == null) return;
        ConfigData cfg = CONFIG.get();
        if (cfg == null || !cfg.rotationSuggestion180 || !cfg.shouldAllowLauncher180("com.android.launcher")) return;
        Object rh = ReflectCache.invoke(sLauncherGetRotHelperMethod, launcher);
        if (rh != null) ReflectCache.invoke(sRotHelperForceNotifyMethod, rh);
    }

    private static boolean isTaskListFrozen(Object deviceState) {
        Object helper = sGetRotationTouchHelperMethod != null
                ? ReflectCache.invoke(sGetRotationTouchHelperMethod, deviceState) : null;
        if (helper == null) return false;
        Method m = sIsTaskListFrozenMethod;
        if (m == null) {
            m = ReflectCache.findMethodOptional(helper.getClass(), "isTaskListFrozen");
            sIsTaskListFrozenMethod = m;
        }
        return m != null && Boolean.TRUE.equals(ReflectCache.invoke(m, helper));
    }

    private static boolean isNavBarHiddenForTopApp() {
        ConfigData cfg = CONFIG.get();
        if (cfg == null || !cfg.hasAnyNavHideRule()) return false;
        if (cfg.hideNavBar) {
            boolean hasShow = false;
            if (cfg.appBarModes != null) {
                for (Integer p : cfg.appBarModes.values()) {
                    if (p != null && BarPolicy.unpackNavBarMode(p) == BarPolicy.BAR_MODE_SHOW) { hasShow = true; break; }
                }
            }
            if (!hasShow) return true;
        }
        return cfg.shouldHideNavBar(getTopPackageNameCached());
    }

    private static String getTopPackageNameCached() {
        long now = SystemClock.uptimeMillis();
        if (sCachedTopPkgAtMs > 0L && (now - sCachedTopPkgAtMs) < 250L) return sCachedTopPkg;
        if (sAmw == null && sAmwGetInstanceMethod != null) sAmw = ReflectCache.invoke(sAmwGetInstanceMethod, null);
        Object raw = (sAmw != null && sAmwGetRunningTaskMethod != null) ? ReflectCache.invoke(sAmwGetRunningTaskMethod, sAmw) : null;
        ComponentName top = (raw instanceof ActivityManager.RunningTaskInfo) ? ((ActivityManager.RunningTaskInfo) raw).topActivity : null;
        sCachedTopPkg = top != null ? top.getPackageName() : null;
        sCachedTopPkgAtMs = now;
        return sCachedTopPkg;
    }
}
