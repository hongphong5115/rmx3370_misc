package com.realme.xposed.server;

import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared system_server background worker, Binder identity guard, and cached
 * WindowManagerService / DisplayContent / DisplayPolicy reflection helpers.
 */
public final class ServerEnv {

    private static final Object WORKER_LOCK = new Object();
    private static final AtomicBoolean sWmInit = new AtomicBoolean(false);
    private static volatile Handler sHandler;

    private static volatile Field sDcIsDefaultDisplayField;
    private static volatile Field sDcDisplayPolicyField;
    private static volatile Method sDcUpdateOrientationMethod;
    private static volatile Method sDcSetLayoutNeededMethod;
    private static volatile Method sDcGetInsetsStateControllerMethod;

    private static volatile Field sDpHandlerField;
    private static volatile Method sDpIsKeyguardShowingMethod;

    private static volatile Field sWmsGlobalLockField;
    private static volatile Method sWmsRequestTraversalMethod;
    private static volatile Method sWmsGetDefaultDisplayContentLockedMethod;

    private ServerEnv() {}

    public static void init(ClassLoader cl) {
        getHandler();
        if (!sWmInit.compareAndSet(false, true)) return;
        Class<?> dcCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayContent");
        if (dcCls != null) {
            sDcIsDefaultDisplayField = ReflectCache.findField(dcCls, "isDefaultDisplay");
            sDcDisplayPolicyField = ReflectCache.findField(dcCls, "mDisplayPolicy");
            sDcUpdateOrientationMethod = ReflectCache.findMethodOptional(dcCls, "updateOrientation");
            sDcSetLayoutNeededMethod = ReflectCache.findMethodOptional(dcCls, "setLayoutNeeded");
            sDcGetInsetsStateControllerMethod = ReflectCache.findMethodOptional(dcCls, "getInsetsStateController");
        }
        Class<?> dpCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayPolicy");
        if (dpCls != null) {
            sDpHandlerField = ReflectCache.findField(dpCls, "mHandler");
            sDpIsKeyguardShowingMethod = ReflectCache.findMethod(dpCls, "isKeyguardShowing");
        }
        Class<?> wmsCls = ReflectCache.findClass(cl, "com.android.server.wm.WindowManagerService");
        if (wmsCls != null) {
            sWmsGlobalLockField = ReflectCache.findField(wmsCls, "mGlobalLock");
            sWmsRequestTraversalMethod = ReflectCache.findMethod(wmsCls, "requestTraversal");
            sWmsGetDefaultDisplayContentLockedMethod = ReflectCache.findMethodOptional(
                    wmsCls, "getDefaultDisplayContentLocked");
        }
    }

    public static Handler getHandler() {
        Handler h = sHandler;
        if (h != null) return h;
        synchronized (WORKER_LOCK) {
            if (sHandler != null) return sHandler;
            try {
                HandlerThread ht = new HandlerThread("realme-server", Process.THREAD_PRIORITY_DEFAULT);
                ht.setDaemon(true);
                ht.start();
                sHandler = new Handler(ht.getLooper());
            } catch (RuntimeException e) {
                ReflectCache.logOnce("server-worker", "ServerEnv worker start failed", e);
                sHandler = new Handler(Looper.getMainLooper());
            }
            return sHandler;
        }
    }

    public static void post(Runnable task) {
        if (task != null) getHandler().post(task);
    }

    public static void withClearedIdentity(Runnable action) {
        if (action == null) return;
        long id = Binder.clearCallingIdentity();
        try { action.run(); } finally { Binder.restoreCallingIdentity(id); }
    }

    public static boolean isDefaultDisplay(Object dc) {
        return dc != null && ReflectCache.getBoolean(sDcIsDefaultDisplayField, dc, false);
    }

    public static Object getDisplayPolicy(Object dc) {
        return dc != null ? ReflectCache.getObject(sDcDisplayPolicyField, dc) : null;
    }

    public static boolean isKeyguardShowing(Object dp) {
        return dp != null && Boolean.TRUE.equals(ReflectCache.invoke(sDpIsKeyguardShowingMethod, dp));
    }

    public static boolean withGlobalLock(Object wms, Runnable action) {
        Object lock = wms != null ? ReflectCache.getObject(sWmsGlobalLockField, wms) : null;
        if (lock == null || action == null) return false;
        synchronized (lock) { action.run(); }
        return true;
    }

    public static boolean postOnDisplayHandler(Object dp, Runnable task) {
        Object h = dp != null ? ReflectCache.getObject(sDpHandlerField, dp) : null;
        return (h instanceof Handler) && task != null && ((Handler) h).post(task);
    }

    public static void requestTraversal(Object wms) { if (wms != null) ReflectCache.invoke(sWmsRequestTraversalMethod, wms); }
    public static void updateOrientation(Object dc) { if (dc != null) ReflectCache.invoke(sDcUpdateOrientationMethod, dc); }
    public static void setLayoutNeeded(Object dc) { if (dc != null) ReflectCache.invoke(sDcSetLayoutNeededMethod, dc); }
    public static Object getInsetsStateController(Object dc) { return dc != null ? ReflectCache.invoke(sDcGetInsetsStateControllerMethod, dc) : null; }
    public static Object getDefaultDisplayContentLocked(Object wms) { return wms != null ? ReflectCache.invoke(sWmsGetDefaultDisplayContentLockedMethod, wms) : null; }
}
