package com.realme.xposed;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.Display;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/** Interactive top-edge swipe-down gesture to pull down Action Center when Status Bar is hidden. */
final class TopShadeDragController {

    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());
    private static volatile ClassLoader sClassLoader;
    private static volatile BooleanSupplier sKeepAlive, sAcceptDrag;
    private static volatile WeakReference<View> sPhoneStatusBarViewRef;
    private static volatile WeakReference<Object> sPanelCtrlRef, sCommandQueueRef;

    private static volatile Object sMonitor, sReceiver;
    private static volatile boolean sUnsupported;

    private static volatile Method sIsFullyCollapsedMethod, sPanelsEnabledMethod;
    private static volatile Class<?> sInputListenerCls;
    private static volatile Constructor<?> sInputMonitorCtor;
    private static volatile Method sGetInputReceiverMethod, sPilferMethod, sMonitorDisposeMethod, sReceiverDisposeMethod, sSetBatchingEnabledMethod;

    private static boolean sEligible, sDecided, sActive, sPilfered, sTransientOnly;
    private static float sDownX, sDownY, sTouchSlop = 24f, sMinTopZonePx = 126f, sLandscapeEdgePx = 48f, sLandscapeBezelPx = 30f;
    private static long sDownTime;

    private TopShadeDragController() {}

    static void init(ClassLoader cl, BooleanSupplier keepAlive, BooleanSupplier acceptDrag) {
        sClassLoader = cl;
        sKeepAlive = keepAlive;
        sAcceptDrag = acceptDrag;

        Class<?> npvc = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_NOTIF_PANEL_VIEW_CTRL);
        if (npvc != null) {
            sIsFullyCollapsedMethod = ReflectCache.findMethod(npvc, "isFullyCollapsed");
            ReflectCache.hookAllCtors(npvc, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { sPanelCtrlRef = new WeakReference<>(p.thisObject); }
            });
        }
        Class<?> cq = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_COMMAND_QUEUE);
        if (cq != null) {
            sPanelsEnabledMethod = ReflectCache.findMethod(cq, "panelsEnabled");
            ReflectCache.hookAllCtors(cq, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { sCommandQueueRef = new WeakReference<>(p.thisObject); }
            });
        }

        initInputMonitorReflection(cl);

        Class<?> psbv = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_PHONE_STATUS_BAR_VIEW);
        if (psbv == null) return;
        ReflectCache.hook(psbv, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                View v = (View) p.thisObject;
                Display d = v.getDisplay();
                if (d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY) return;
                sPhoneStatusBarViewRef = new WeakReference<>(v);
                refreshMetrics(v);
                syncMonitorState();
            }
        });
        ReflectCache.hook(psbv, "onConfigurationChanged", Configuration.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.thisObject == getStatusBarView()) refreshMetrics((View) p.thisObject);
            }
        });
        ReflectCache.hook(psbv, "onDetachedFromWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.thisObject == getStatusBarView()) { sPhoneStatusBarViewRef = null; syncMonitorState(); }
            }
        });
    }

    private static void initInputMonitorReflection(ClassLoader cl) {
        Class<?> imc = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_INPUT_MONITOR_COMPAT);
        Class<?> listener = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_INPUT_EVENT_LISTENER);
        if (imc == null || listener == null) { sUnsupported = true; return; }
        try {
            Constructor<?> c = imc.getDeclaredConstructor(String.class, int.class);
            c.setAccessible(true);
            sInputMonitorCtor = c;
        } catch (NoSuchMethodException e) {
            ReflectCache.logOnce("topdrag-ctor", "InputMonitorCompat ctor missing", e);
            sUnsupported = true;
            return;
        }
        sInputListenerCls = listener;
        sPilferMethod = ReflectCache.findMethod(imc, "pilferPointers");
        sMonitorDisposeMethod = ReflectCache.findMethod(imc, "dispose");
        sGetInputReceiverMethod = ReflectCache.findMethod(imc, "getInputReceiver", Looper.class, Choreographer.class, listener);
        if (sGetInputReceiverMethod == null) sUnsupported = true;
    }

    static void syncMonitorState() {
        if (Looper.myLooper() != Looper.getMainLooper()) { sMainHandler.post(TopShadeDragController::syncMonitorState); return; }
        boolean need = sKeepAlive != null && sKeepAlive.getAsBoolean() && getStatusBarView() != null;
        if (!need) { disposeMonitor(); return; }
        if (sUnsupported || sMonitor != null || sInputMonitorCtor == null || sGetInputReceiverMethod == null) return;

        Object monitor = null, receiver = null;
        try {
            monitor = sInputMonitorCtor.newInstance("realme-top-shade", Display.DEFAULT_DISPLAY);
            Object listener = ReflectCache.singleMethodProxy(sClassLoader, sInputListenerCls, "onInputEvent", args -> {
                if (args != null && args.length > 0 && args[0] instanceof MotionEvent) handleInputEvent((MotionEvent) args[0]);
                return null;
            });
            receiver = ReflectCache.invoke(sGetInputReceiverMethod, monitor, Looper.getMainLooper(), Choreographer.getInstance(), listener);
            if (receiver == null) { ReflectCache.invoke(sMonitorDisposeMethod, monitor); return; }
            if (sReceiverDisposeMethod == null) sReceiverDisposeMethod = ReflectCache.findMethod(receiver.getClass(), "dispose");
            if (sSetBatchingEnabledMethod == null) {
                sSetBatchingEnabledMethod = ReflectCache.findMethodOptional(receiver.getClass(), "setBatchingEnabled", boolean.class);
            }
            if (sSetBatchingEnabledMethod != null) ReflectCache.invoke(sSetBatchingEnabledMethod, receiver, Boolean.FALSE);
            sMonitor = monitor;
            sReceiver = receiver;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (receiver != null) ReflectCache.invoke(sReceiverDisposeMethod, receiver);
            if (monitor != null) ReflectCache.invoke(sMonitorDisposeMethod, monitor);
            ReflectCache.logOnce("topdrag-sync", "TopShadeDrag sync err", e);
        }
    }

    private static void disposeMonitor() {
        if (sReceiver != null) ReflectCache.invoke(sReceiverDisposeMethod, sReceiver);
        if (sMonitor != null) ReflectCache.invoke(sMonitorDisposeMethod, sMonitor);
        sReceiver = null; sMonitor = null;
        sEligible = false; sDecided = false; sActive = false; sPilfered = false; sTransientOnly = false;
    }

    private static void handleInputEvent(MotionEvent me) {
        int action = me.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            sEligible = false; sDecided = false; sActive = false; sPilfered = false; sTransientOnly = false;
            if (sAcceptDrag == null || !sAcceptDrag.getAsBoolean()
                    || ForegroundAppTracker.isKeyguardShowing() || me.getPointerCount() != 1) return;
            View sb = getStatusBarView();
            float y = me.getY();
            boolean transientOnly = ForegroundAppTracker.isStatusBarAppHidden();
            float topLimit = transientOnly
                    ? Math.max(sb != null ? sb.getHeight() : 0, sLandscapeEdgePx)
                    : Math.max(sb != null ? sb.getHeight() : 0, sMinTopZonePx);
            if (sb == null || y < 0f || y > topLimit || !isPanelFullyCollapsed()) return;
            sDownX = me.getX(); sDownY = y; sDownTime = me.getDownTime();
            sTransientOnly = transientOnly;
            sEligible = true;
            if (isLandscape(sb) && y <= sLandscapeBezelPx && (sTransientOnly || arePanelsEnabled())) {
                ReflectCache.invoke(sPilferMethod, sMonitor);
                sPilfered = true;
            }
            return;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN && !sActive) {
            sEligible = false; sDecided = true; sTransientOnly = false; return;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (sActive) { forwardToStatusBar(me); return; }
            if (!sEligible || sDecided) return;
            View sb = getStatusBarView();
            if (sb == null) { sEligible = false; return; }
            float dx = me.getX() - sDownX, dy = me.getY() - sDownY;
            if ((Math.abs(dx) > sTouchSlop && Math.abs(dx) > Math.max(0f, dy)) || dy < -sTouchSlop) {
                sDecided = true; sEligible = false; return;
            }
            float triggerSlop = (isLandscape(sb) && sDownY <= sLandscapeEdgePx)
                    ? 3f
                    : Math.max(6f, sTouchSlop * 0.40f);
            if (dy > triggerSlop && dy >= Math.abs(dx)) {
                sDecided = true;
                if (sTransientOnly) {
                    if (!sPilfered) {
                        ReflectCache.invoke(sPilferMethod, sMonitor);
                        sPilfered = true;
                    }
                    return;
                }
                if (!arePanelsEnabled() || !isPanelFullyCollapsed()) { sEligible = false; return; }
                if (!sPilfered) {
                    ReflectCache.invoke(sPilferMethod, sMonitor);
                    sPilfered = true;
                }
                sActive = true;
                MotionEvent down = MotionEvent.obtain(sDownTime, sDownTime, MotionEvent.ACTION_DOWN, sDownX, sDownY, 0);
                down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                try { sb.onTouchEvent(down); } finally { down.recycle(); }
                forwardToStatusBar(me);
            }
            return;
        }
        if (sActive) forwardToStatusBar(me);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            sActive = false; sEligible = false; sDecided = false; sPilfered = false; sTransientOnly = false;
        }
    }

    private static void forwardToStatusBar(MotionEvent me) {
        View sb = getStatusBarView();
        if (sb == null || me == null) return;
        MotionEvent copy = MotionEvent.obtain(me);
        copy.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try { sb.onTouchEvent(copy); }
        catch (RuntimeException e) { ReflectCache.logOnce("topdrag-fwd", "forwardToStatusBar err", e); }
        finally { copy.recycle(); }
    }

    static boolean isPanelFullyCollapsed() {
        Object npvc = sPanelCtrlRef != null ? sPanelCtrlRef.get() : null;
        return npvc != null && Boolean.TRUE.equals(ReflectCache.invoke(sIsFullyCollapsedMethod, npvc));
    }

    private static boolean arePanelsEnabled() {
        Object cq = sCommandQueueRef != null ? sCommandQueueRef.get() : null;
        return cq == null || sPanelsEnabledMethod == null || Boolean.TRUE.equals(ReflectCache.invoke(sPanelsEnabledMethod, cq));
    }

    private static void refreshMetrics(View v) {
        Context ctx = v != null ? v.getContext() : null;
        if (ctx != null) {
            float density = ctx.getResources().getDisplayMetrics().density;
            sTouchSlop = ViewConfiguration.get(ctx).getScaledTouchSlop();
            sMinTopZonePx = Math.round(42f * density);
            sLandscapeEdgePx = Math.round(16f * density);
            sLandscapeBezelPx = Math.round(10f * density);
        }
    }

    private static boolean isLandscape(View v) {
        return v != null && v.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private static View getStatusBarView() {
        return sPhoneStatusBarViewRef != null ? sPhoneStatusBarViewRef.get() : null;
    }
}
