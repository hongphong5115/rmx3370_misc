package com.realme.xposed;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.os.UserManager;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ActionSpec;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Replaces RMX3370RU's RU Chrome dock search widget with native Google SearchWidgetProvider,
 * applies dock geometry/scale, prevents host-view shrinking, and dispatches dock long-press.
 */
final class LauncherBottomSearchHook {

    private static final long LONG_PRESS_DEBOUNCE_MS = 450L;
    private static final ThreadLocal<Integer> sGoogleDockScopeDepth = ThreadLocal.withInitial(() -> 0);

    private static final class StockGeom {
        final int width, bottomMargin, screenW;
        final float density;
        StockGeom(int w, int b, int sw, float d) { width = w; bottomMargin = b; screenW = sw; density = d; }
    }

    private static volatile long sLastLongPressMs;
    private static volatile WeakReference<View> sBottomViewRef = new WeakReference<>(null);
    private static volatile Method sImplGetBottomViewMethod;
    private static final Map<ViewGroup.LayoutParams, StockGeom> sStockGeoms =
            Collections.synchronizedMap(new WeakHashMap<>());

    private LauncherBottomSearchHook() {}

    static void init() {
        hookFeatureSupportAndRuOverride();
        hookBottomWidgetGeometry();
        hookHostViewAntiShrink();
        hookWidgetLongPressPopup();
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        if (newCfg == null) return;
        if (oldCfg != null && oldCfg.dockSearchWidthPx == newCfg.dockSearchWidthPx
                && oldCfg.dockSearchBottomMarginPx == newCfg.dockSearchBottomMarginPx
                && oldCfg.dockSearchScalePercent == newCfg.dockSearchScalePercent) return;
        LauncherHook.postMain(() -> {
            View v = sBottomViewRef.get();
            if (v != null && v.isAttachedToWindow()) applyDesktopMatchedWidth(v);
        });
    }

    private static void hookFeatureSupportAndRuOverride() {
        Class<?> commonUtils = LauncherReflect.sCommonUtilsCls;
        Class<?> container = LauncherReflect.sBottomContainerCls;
        Class<?> versionInfo = LauncherReflect.sVersionInfoCls;

        if (commonUtils != null) {
            ReflectCache.hook(commonUtils, "featureSupport", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) { p.setResult(Boolean.TRUE); }
            });
            ReflectCache.hook(commonUtils, "isBottomSearchWidget", ComponentName.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length > 0 && p.args[0] instanceof ComponentName) {
                        ComponentName cn = (ComponentName) p.args[0];
                        if (ColorOs13Symbols.PKG_GSA.equals(cn.getPackageName())
                                && ColorOs13Symbols.GSA_SEARCH_WIDGET_PROVIDER.equals(cn.getClassName())) {
                            p.setResult(Boolean.TRUE);
                        }
                    }
                }
            });
        }

        if (versionInfo == null || commonUtils == null || container == null) return;
        XC_MethodHook scopeHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                Integer cur = sGoogleDockScopeDepth.get();
                sGoogleDockScopeDepth.set((cur != null ? cur : 0) + 1);
                if (container.isInstance(p.thisObject)) clearNonGoogleWidgetIdIfNeeded((View) p.thisObject);
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Integer cur = sGoogleDockScopeDepth.get();
                int next = (cur != null ? cur : 0) - 1;
                if (next <= 0) sGoogleDockScopeDepth.remove(); else sGoogleDockScopeDepth.set(next);
            }
        };
        ReflectCache.hook(container, "inflateAndBindSearchBox", scopeHook);
        ReflectCache.hook(commonUtils, "getBottomSearchHeight", Context.class, scopeHook);
        ReflectCache.hook(versionInfo, "isRussianVersion", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                Integer d = sGoogleDockScopeDepth.get();
                if (d != null && d > 0) p.setResult(Boolean.FALSE);
            }
        });
    }

    private static void clearNonGoogleWidgetIdIfNeeded(View container) {
        Context ctx = container != null ? container.getContext() : null;
        if (ctx == null) return;
        UserManager um = ctx.getSystemService(UserManager.class);
        if (um != null && !um.isUserUnlocked()) return;
        int id = LauncherReflect.getBottomAppWidgetId(ctx);
        if (id == -1) return;
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(ctx);
            AppWidgetProviderInfo info = awm != null ? awm.getAppWidgetInfo(id) : null;
            if (info == null || info.provider == null
                    || !ColorOs13Symbols.PKG_GSA.equals(info.provider.getPackageName())
                    || !ColorOs13Symbols.GSA_SEARCH_WIDGET_PROVIDER.equals(info.provider.getClassName())) {
                LauncherReflect.deleteBottomAppWidgetId(ctx);
            }
        } catch (RuntimeException e) { ReflectCache.logOnce("lsearch:clear-id", "clearNonGoogleWidgetId err", e); }
    }

    private static void hookBottomWidgetGeometry() {
        Class<?> impl = LauncherReflect.sBottomImplCls;
        if (impl == null) return;
        sImplGetBottomViewMethod = ReflectCache.findMethod(impl, "getBottomView");
        ReflectCache.hookAll(impl, "addOrDeleteBottomWidget", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object v = ReflectCache.invoke(sImplGetBottomViewMethod, p.thisObject);
                if (v instanceof View) applyDesktopMatchedWidth((View) v);
            }
        });
    }

    private static void applyDesktopMatchedWidth(View bottomView) {
        if (bottomView == null) return;
        if (sBottomViewRef.get() != bottomView) sBottomViewRef = new WeakReference<>(bottomView);
        if (!(bottomView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) bottomView.getLayoutParams();
        Context ctx = bottomView.getContext();
        if (ctx == null) return;
        LauncherHook.ensureConfigStarted(ctx);
        ConfigData cfg = LauncherHook.currentConfig();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int screenW = ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                ? dm.widthPixels : Math.min(dm.widthPixels, dm.heightPixels);
        StockGeom stock = sStockGeoms.get(lp);
        if (stock == null || stock.screenW != screenW || Math.abs(stock.density - dm.density) > 0.01f) {
            stock = new StockGeom(lp.width, lp.bottomMargin, screenW, dm.density);
            sStockGeoms.put(lp, stock);
        }

        int autoW = Math.min(screenW, Math.max(Math.min(screenW, stock.width), screenW - Math.round(32f * dm.density)));
        int targetW = cfg.dockSearchWidthPx > 0 ? Math.max(400, Math.min(screenW, cfg.dockSearchWidthPx)) : autoW;
        int targetBottom = cfg.dockSearchBottomMarginPx >= 0
                ? Math.max(0, Math.min(600, cfg.dockSearchBottomMarginPx))
                : Math.max(0, Math.round(stock.bottomMargin * 0.55f));
        if ((targetW > 0 && lp.width != targetW) || lp.bottomMargin != targetBottom) {
            if (targetW > 0) lp.width = targetW;
            lp.bottomMargin = targetBottom;
            bottomView.setLayoutParams(lp);
        }

        float scale = ConfigData.clampDockSearchScale(cfg.dockSearchScalePercent) / 100f;
        if (Math.abs(scale - 1f) <= 0.001f) {
            bottomView.resetPivot();
        } else {
            int pw = targetW > 0 ? targetW : bottomView.getWidth();
            int ph = lp.height > 0 ? lp.height : bottomView.getHeight();
            if (pw > 0) bottomView.setPivotX(pw * 0.5f);
            if (ph > 0) bottomView.setPivotY(ph * 0.5f);
        }
        if (Math.abs(bottomView.getScaleX() - scale) > 0.001f) bottomView.setScaleX(scale);
        if (Math.abs(bottomView.getScaleY() - scale) > 0.001f) bottomView.setScaleY(scale);
    }

    private static void hookHostViewAntiShrink() {
        Class<?> host = LauncherReflect.sHostViewCls;
        if (host == null) return;
        XC_MethodHook cancelAndReset = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (LauncherReflect.isSearchBoxHostView(p.thisObject)) {
                    resetHost((ViewGroup) p.thisObject, true);
                    p.setResult(null);
                }
            }
        };
        ReflectCache.hookAll(host, "scaleFirstChildIfNeeded", cancelAndReset);
        ReflectCache.hookAll(host, "changePaddingIfNecessary", cancelAndReset);
        ReflectCache.hookAll(host, "scaleOtherWidgetSizeIfNeeded", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (LauncherReflect.isSearchBoxHostView(p.thisObject)) p.setResult(null);
            }
        });
        ReflectCache.hookAll(host, "onLayout", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (LauncherReflect.isSearchBoxHostView(p.thisObject)) resetHost((ViewGroup) p.thisObject, false);
            }
        });
    }

    private static void resetHost(ViewGroup host, boolean allowSetPadding) {
        if (allowSetPadding && (host.getPaddingLeft() != 0 || host.getPaddingTop() != 0
                || host.getPaddingRight() != 0 || host.getPaddingBottom() != 0)) {
            host.setPadding(0, 0, 0, 0);
        }
        View child = host.getChildCount() > 0 ? host.getChildAt(0) : null;
        if (child != null) {
            if (child.getScaleX() != 1f) child.setScaleX(1f);
            if (child.getScaleY() != 1f) child.setScaleY(1f);
        }
    }

    private static void hookWidgetLongPressPopup() {
        Class<?> container = LauncherReflect.sBottomContainerCls;
        if (container == null) return;
        ReflectCache.hook(container, "showSettingPopup", View.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                View target = (p.args != null && p.args.length > 0 && p.args[0] instanceof View)
                        ? (View) p.args[0] : (p.thisObject instanceof View ? (View) p.thisObject : null);
                Context ctx = target != null ? target.getContext() : null;
                if (ctx == null) return;
                LauncherHook.ensureConfigStarted(ctx);
                ConfigData cfg = LauncherHook.currentConfig();
                if (cfg == null || !cfg.dockSearchLongPressEnabled
                        || TextUtils.isEmpty(cfg.dockSearchLongPressAction)
                        || ActionSpec.ACTION_NONE.equals(cfg.dockSearchLongPressAction)) return;
                p.setResult(null);
                long now = SystemClock.uptimeMillis();
                if (now - sLastLongPressMs < LONG_PRESS_DEBOUNCE_MS) return;
                sLastLongPressMs = now;
                target.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                LauncherHook.triggerDockLongPress(ctx);
            }
        });
    }
}
