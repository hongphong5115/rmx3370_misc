package com.realme.xposed;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ActionSpec;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Method;

/** Tracks foreground app package, Keyguard/Shade state, and fullscreen transient bars in SystemUI. */
final class ForegroundAppTracker {

    private static final int WINDOW_STATUS_BAR = 1, WINDOW_STATE_HIDDEN = 2;
    private static final int ITYPE_STATUS_BAR = 0, ITYPE_NAVIGATION_BAR = 1;

    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());
    private static volatile String sTopPackage;
    private static volatile boolean sKeyguardShowing, sKeyguardOccluded, sShadeExpanded;
    private static volatile boolean sStatusAppHidden, sStatusTransientShown, sNavTransientShown;
    private static volatile Object sAmw;
    private static volatile Method sAmwGetRunningTaskMethod;
    private static volatile Runnable sOnStateChanged;

    private static final Runnable sBgTopRefresh = () -> {
        if (refreshTopPackageFromAmw()) notifyStateChangedOnMain();
    };

    private ForegroundAppTracker() {}

    static void init(ClassLoader cl, Runnable onStateChanged) {
        sOnStateChanged = onStateChanged;

        Class<?> amwCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_ACTIVITY_MANAGER_WRAPPER);
        if (amwCls != null) {
            sAmw = ReflectCache.invoke(ReflectCache.findMethod(amwCls, "getInstance"), null);
            sAmwGetRunningTaskMethod = ReflectCache.findMethod(amwCls, "getRunningTask");
            requestRefreshAsync(null);
        }

        Class<?> implCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_TASK_STACK_CHANGE_IMPL);
        if (implCls != null) {
            ReflectCache.hook(implCls, "onTaskMovedToFront", ActivityManager.RunningTaskInfo.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    ActivityManager.RunningTaskInfo info = (ActivityManager.RunningTaskInfo) p.args[0];
                    if (info != null && info.topActivity != null) updateTopPackage(info.topActivity.getPackageName());
                }
            });
            ReflectCache.hookAll(implCls, "onTaskCreated", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length >= 2 && p.args[1] instanceof ComponentName) {
                        updateTopPackage(((ComponentName) p.args[1]).getPackageName());
                    }
                }
            });
            ReflectCache.hook(implCls, "onTaskStackChanged", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Handler bg = SystemUiHook.CONFIG.getBackgroundHandler();
                    if (bg != null) {
                        bg.removeCallbacks(sBgTopRefresh);
                        bg.post(sBgTopRefresh);
                        bg.postDelayed(sBgTopRefresh, 200L);
                    }
                }
            });
        }

        Class<?> cqCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_COMMAND_QUEUE);
        if (cqCls != null) {
            ReflectCache.hookAll(cqCls, "onSystemBarAttributesChanged", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length >= 2 && Integer.valueOf(0).equals(p.args[0])) {
                        Object last = p.args[p.args.length - 1];
                        if (last instanceof String) updateTopPackage((String) last);
                    }
                }
            });
            ReflectCache.hook(cqCls, "setWindowState", int.class, int.class, int.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (Integer.valueOf(0).equals(p.args[0]) && Integer.valueOf(WINDOW_STATUS_BAR).equals(p.args[1])) {
                        boolean hidden = Integer.valueOf(WINDOW_STATE_HIDDEN).equals(p.args[2]);
                        if (hidden != sStatusAppHidden) sStatusAppHidden = hidden;
                    }
                }
            });
            ReflectCache.hook(cqCls, "showTransient", int.class, int[].class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!Integer.valueOf(0).equals(p.args[0]) || !(p.args[1] instanceof int[])) return;
                    int[] types = (int[]) p.args[1];
                    boolean statusHit = containsType(types, ITYPE_STATUS_BAR);
                    boolean navHit = containsType(types, ITYPE_NAVIGATION_BAR);
                    boolean changed = (statusHit && !sStatusTransientShown) || (navHit && !sNavTransientShown);
                    if (statusHit) sStatusTransientShown = true;
                    if (navHit) sNavTransientShown = true;
                    if (changed) notifyStateChangedImmediateIfMain();
                }
            });
            ReflectCache.hook(cqCls, "abortTransient", int.class, int[].class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!Integer.valueOf(0).equals(p.args[0]) || !(p.args[1] instanceof int[])) return;
                    int[] types = (int[]) p.args[1];
                    boolean statusHit = containsType(types, ITYPE_STATUS_BAR);
                    boolean navHit = containsType(types, ITYPE_NAVIGATION_BAR);
                    boolean changed = (statusHit && sStatusTransientShown) || (navHit && sNavTransientShown);
                    if (statusHit) sStatusTransientShown = false;
                    if (navHit) sNavTransientShown = false;
                    if (changed) notifyStateChangedImmediateIfMain();
                }
            });
        }

        Class<?> kscCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_KEYGUARD_STATE_CTRL_IMPL);
        if (kscCls != null) {
            ReflectCache.hook(kscCls, "notifyKeyguardState", boolean.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    boolean showing = Boolean.TRUE.equals(p.args[0]), occluded = Boolean.TRUE.equals(p.args[1]);
                    if (showing != sKeyguardShowing || occluded != sKeyguardOccluded) {
                        sKeyguardShowing = showing;
                        sKeyguardOccluded = occluded;
                        if (showing && !occluded) {
                            sStatusTransientShown = false;
                            sNavTransientShown = false;
                        }
                        notifyStateChangedOnMain();
                    }
                }
            });
        }

        Class<?> nswCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_NOTIF_SHADE_WINDOW_CTRL_IMPL);
        if (nswCls != null) {
            ReflectCache.hook(nswCls, "setPanelExpanded", boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    boolean expanded = Boolean.TRUE.equals(p.args[0]);
                    if (expanded != sShadeExpanded) {
                        sShadeExpanded = expanded;
                        notifyStateChangedOnMain();
                    }
                }
            });
        }
    }

    static String getTopPackage() { return sTopPackage; }
    static boolean isKeyguardShowing() { return sKeyguardShowing; }
    static boolean isOnLockscreen() { return sKeyguardShowing && !sKeyguardOccluded; }
    static boolean isShadeExpanded() { return sShadeExpanded; }
    static boolean isStatusTransientShown() { return sStatusTransientShown; }
    static boolean isNavTransientShown() { return sNavTransientShown; }
    static boolean isStatusBarAppHidden() { return sStatusAppHidden && !sStatusTransientShown; }

    static void requestRefreshAsync(Runnable afterMain) {
        Handler bg = SystemUiHook.CONFIG.getBackgroundHandler();
        if (bg == null) { if (afterMain != null) sMainHandler.post(afterMain); return; }
        bg.post(() -> {
            refreshTopPackageFromAmw();
            if (afterMain != null) sMainHandler.post(afterMain);
        });
    }

    private static boolean refreshTopPackageFromAmw() {
        Object raw = (sAmw != null && sAmwGetRunningTaskMethod != null)
                ? ReflectCache.invoke(sAmwGetRunningTaskMethod, sAmw) : null;
        ComponentName top = (raw instanceof ActivityManager.RunningTaskInfo)
                ? ((ActivityManager.RunningTaskInfo) raw).topActivity : null;
        String pkg = top != null ? top.getPackageName() : null;
        if (ActionSpec.isTrackableForegroundPackage(pkg) && !TextUtils.equals(pkg, sTopPackage)) {
            sTopPackage = pkg;
            sStatusTransientShown = false;
            sNavTransientShown = false;
            return true;
        }
        return false;
    }

    private static void updateTopPackage(String pkg) {
        if (ActionSpec.isTrackableForegroundPackage(pkg) && !TextUtils.equals(pkg, sTopPackage)) {
            sTopPackage = pkg;
            sStatusTransientShown = false;
            sNavTransientShown = false;
            notifyStateChangedOnMain();
        }
    }

    private static void notifyStateChangedOnMain() {
        if (sOnStateChanged != null) sMainHandler.post(sOnStateChanged);
    }

    private static void notifyStateChangedImmediateIfMain() {
        Runnable cb = sOnStateChanged;
        if (cb == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) cb.run();
        else sMainHandler.post(cb);
    }

    private static boolean containsType(int[] types, int target) {
        for (int t : types) if (t == target) return true;
        return false;
    }
}
