package com.realme.xposed;

import android.content.Context;
import android.graphics.Rect;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Reclaims empty vertical gap above Hotseat (hidden page dots) and optional top status-bar gap. */
final class LauncherPageGapHook {

    private static final String EXTRA_SAVED_PADDING = "com_realme_saved_ws_padding";
    private static final Map<ViewGroup, Integer> sStockPt = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ViewGroup, Integer> sStockPb = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<View, Boolean> sHotseatWatched = Collections.synchronizedMap(new WeakHashMap<>());
    private static final AtomicBoolean sHotseatSyncPosted = new AtomicBoolean(false);

    private static volatile boolean sEnabled, sTopEnabled, sApplying;
    private static volatile WeakReference<ViewGroup> sWorkspaceRef = new WeakReference<>(null);
    private static volatile Field sWsLauncherField, sWsInsetsField, sHotseatLauncherField, sDpWorkspacePaddingField;
    private static volatile Method sWsUpdateWidgetsMethod, sLauncherGetDpMethod, sLauncherGetHotseatMethod, sLauncherGetWsMethod;

    private static final class SavedPadding {
        final Rect wp; final int origTop, origBottom, targetPt, targetPb;
        SavedPadding(Rect wp, int ot, int ob, int tt, int tb) { this.wp = wp; origTop = ot; origBottom = ob; targetPt = tt; targetPb = tb; }
    }

    private LauncherPageGapHook() {}

    static void init(ClassLoader cl) {
        Class<?> lCls = LauncherReflect.sLauncherCls;
        sLauncherGetDpMethod = ReflectCache.findMethodOptional(lCls, "getDeviceProfile");
        sLauncherGetHotseatMethod = ReflectCache.findMethodOptional(lCls, "getHotseat");
        sLauncherGetWsMethod = ReflectCache.findMethodOptional(lCls, "getWorkspace");

        Class<?> wsCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_WORKSPACE);
        if (wsCls != null) {
            sWsLauncherField = ReflectCache.findField(wsCls, "mLauncher");
            sWsInsetsField = ReflectCache.findFieldOptional(wsCls, "mInsets");
            sWsUpdateWidgetsMethod = ReflectCache.findMethodOptional(wsCls, "updateWorkspaceWidgetsSizes");
            ReflectCache.hook(wsCls, "setInsets", Rect.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (sApplying || !(p.thisObject instanceof ViewGroup)) return;
                    ViewGroup ws = (ViewGroup) p.thisObject;
                    if (sWorkspaceRef.get() != ws) sWorkspaceRef = new WeakReference<>(ws);
                    if (!sEnabled && !sTopEnabled) return;
                    Object launcher = ReflectCache.getObject(sWsLauncherField, ws);
                    Rect wp = resolveWorkspacePadding(launcher);
                    if (wp == null) return;
                    int origTop = wp.top, origBottom = wp.bottom;
                    int stockPb = origBottom + LauncherReflect.getBottomSearchExtraHeight(launcher);
                    sStockPt.put(ws, origTop);
                    sStockPb.put(ws, stockPb);
                    Rect insetsArg = (p.args != null && p.args.length > 0 && p.args[0] instanceof Rect) ? (Rect) p.args[0] : null;
                    int targetPt = sTopEnabled ? computeCompactedTop(ws, origTop, insetsArg) : origTop;
                    int targetPb = sEnabled ? computeCompactedBottom(ws, stockPb, getHotseatReservedHeight(launcher)) : stockPb;
                    p.setObjectExtra(EXTRA_SAVED_PADDING, new SavedPadding(wp, origTop, origBottom, targetPt, targetPb));
                    wp.top = targetPt;
                    wp.bottom = Math.max(0, origBottom + (targetPb - stockPb));
                }

                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Object savedObj = p.getObjectExtra(EXTRA_SAVED_PADDING);
                    if (savedObj instanceof SavedPadding) {
                        SavedPadding s = (SavedPadding) savedObj;
                        s.wp.top = s.origTop;
                        s.wp.bottom = s.origBottom;
                        if (p.thisObject instanceof ViewGroup) {
                            ViewGroup ws = (ViewGroup) p.thisObject;
                            if (ws.getPaddingTop() != s.targetPt || ws.getPaddingBottom() != s.targetPb) syncWorkspaceGap(ws, false);
                        }
                        return;
                    }
                    if (!sApplying && (sEnabled || sTopEnabled) && p.thisObject instanceof ViewGroup) {
                        ViewGroup ws = (ViewGroup) p.thisObject;
                        sStockPt.putIfAbsent(ws, ws.getPaddingTop());
                        sStockPb.putIfAbsent(ws, ws.getPaddingBottom());
                        syncWorkspaceGap(ws, false);
                    }
                }
            });
        }

        Class<?> hsCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.LAUNCHER_OPLUS_HOTSEAT);
        if (hsCls != null) {
            sHotseatLauncherField = ReflectCache.findField(hsCls, "mLauncher");
            ReflectCache.hook(hsCls, "setWindowInsets", Rect.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!sEnabled && !sTopEnabled) return;
                    if (p.thisObject instanceof View) watchHotseat((View) p.thisObject);
                    ViewGroup ws = resolveWorkspaceFromHotseat(p.thisObject);
                    if (ws != null) syncWorkspaceGap(ws, false);
                }
            });
        }
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        boolean nextBottom = newCfg != null && newCfg.collapsePageIndicatorGap;
        boolean nextTop = newCfg != null && newCfg.collapseTopStatusGap;
        if (sEnabled == nextBottom && sTopEnabled == nextTop) return;
        sEnabled = nextBottom;
        sTopEnabled = nextTop;
        LauncherHook.postMain(() -> {
            ViewGroup ws = sWorkspaceRef.get();
            if (ws != null && ws.isAttachedToWindow()) syncWorkspaceGap(ws, true);
        });
    }

    private static void syncWorkspaceGap(ViewGroup ws, boolean allowWidgetResize) {
        if (ws == null || sApplying) return;
        Object launcher = ReflectCache.getObject(sWsLauncherField, ws);
        Integer ptObj = sStockPt.get(ws), pbObj = sStockPb.get(ws);
        if (ptObj == null || pbObj == null) {
            Rect wp = resolveWorkspacePadding(launcher);
            ptObj = wp != null ? wp.top : ws.getPaddingTop();
            pbObj = wp != null ? (wp.bottom + LauncherReflect.getBottomSearchExtraHeight(launcher)) : ws.getPaddingBottom();
            sStockPt.put(ws, ptObj);
            sStockPb.put(ws, pbObj);
        }
        int targetPt = sTopEnabled ? computeCompactedTop(ws, ptObj, null) : ptObj;
        int targetPb = sEnabled ? computeCompactedBottom(ws, pbObj, getHotseatReservedHeight(launcher)) : pbObj;
        if (ws.getPaddingTop() == targetPt && ws.getPaddingBottom() == targetPb) return;
        sApplying = true;
        try {
            ws.setPadding(ws.getPaddingLeft(), targetPt, ws.getPaddingRight(), targetPb);
            if (allowWidgetResize) ReflectCache.invoke(sWsUpdateWidgetsMethod, ws);
        } finally { sApplying = false; }
    }

    private static Rect resolveWorkspacePadding(Object launcher) {
        Object dp = ReflectCache.invoke(sLauncherGetDpMethod, launcher);
        if (dp == null) return null;
        if (sDpWorkspacePaddingField == null) sDpWorkspacePaddingField = ReflectCache.findField(dp.getClass(), "workspacePadding");
        Object wp = ReflectCache.getObject(sDpWorkspacePaddingField, dp);
        return (wp instanceof Rect) ? (Rect) wp : null;
    }

    private static int computeCompactedTop(ViewGroup ws, int stockPt, Rect insetsArg) {
        int safeCutout = 0;
        WindowInsets wi = ws.getRootWindowInsets();
        if (wi != null && wi.getDisplayCutout() != null) safeCutout = wi.getDisplayCutout().getSafeInsetTop();
        Context ctx = ws.getContext();
        if (safeCutout <= 0 && ctx != null) {
            try {
                WindowManager wm = ctx.getSystemService(WindowManager.class);
                DisplayCutout dc = wm != null ? wm.getCurrentWindowMetrics().getWindowInsets().getDisplayCutout() : null;
                if (dc != null) safeCutout = dc.getSafeInsetTop();
            } catch (RuntimeException e) { ReflectCache.logOnce("pagegap:cutout", "cutout query err", e); }
        }
        int insetTop = 0;
        if (insetsArg != null) insetTop = Math.max(0, insetsArg.top);
        else {
            Object raw = ReflectCache.getObject(sWsInsetsField, ws);
            if (raw instanceof Rect) insetTop = Math.max(0, ((Rect) raw).top);
        }
        float d = ctx != null ? ctx.getResources().getDisplayMetrics().density : 3f;
        int desired = (safeCutout > 0 ? safeCutout : Math.round(37f * d)) + Math.round(2f * d);
        return Math.min(stockPt, Math.max(0, desired - insetTop));
    }

    private static int computeCompactedBottom(ViewGroup ws, int stockPb, int hotseatReserved) {
        float d = ws.getContext() != null ? ws.getContext().getResources().getDisplayMetrics().density : 3f;
        int maxReclaim = Math.round(33f * d), targetGap = Math.round(1f * d);
        if (hotseatReserved > 0) {
            if (stockPb <= hotseatReserved + targetGap) return stockPb;
            return Math.max(0, stockPb - Math.min(maxReclaim, Math.max(0, stockPb - hotseatReserved - targetGap)));
        }
        return Math.max(0, stockPb - maxReclaim);
    }

    private static void watchHotseat(View hotseat) {
        if (hotseat == null || Boolean.TRUE.equals(sHotseatWatched.get(hotseat))) return;
        sHotseatWatched.put(hotseat, Boolean.TRUE);
        hotseat.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((!sEnabled && !sTopEnabled) || (t == ot && b == ob)) return;
            ViewGroup ws = resolveWorkspaceFromHotseat(v);
            if (ws != null && sHotseatSyncPosted.compareAndSet(false, true)) {
                WeakReference<ViewGroup> ref = new WeakReference<>(ws);
                if (!ws.post(() -> {
                    sHotseatSyncPosted.set(false);
                    ViewGroup live = ref.get();
                    if (live != null && live.isAttachedToWindow()) syncWorkspaceGap(live, false);
                })) sHotseatSyncPosted.set(false);
            }
        });
    }

    private static int getHotseatReservedHeight(Object launcher) {
        Object hsObj = ReflectCache.invoke(sLauncherGetHotseatMethod, launcher);
        if (!(hsObj instanceof View)) return -1;
        View hs = (View) hsObj;
        watchHotseat(hs);
        if (!(hs.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return -1;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) hs.getLayoutParams();
        int h = hs.getMeasuredHeight() > 0 ? hs.getMeasuredHeight() : lp.height;
        return h > 0 ? h + Math.max(0, lp.bottomMargin) : -1;
    }

    private static ViewGroup resolveWorkspaceFromHotseat(Object hotseat) {
        Object launcher = ReflectCache.getObject(sHotseatLauncherField, hotseat);
        Object ws = launcher != null ? ReflectCache.invoke(sLauncherGetWsMethod, launcher) : null;
        return (ws instanceof ViewGroup) ? (ViewGroup) ws : sWorkspaceRef.get();
    }
}
