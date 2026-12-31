package com.realme.xposed;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XCallback;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Highlights the first hour digit in OnePlus Red (#FFEB0028) on desktop clock/weather widgets. */
final class LauncherClockWidgetHook {

    private static final int MAX_CACHED_IDS_PER_PKG = 256;
    private static final Set<TextView> sWidgetHourViews = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Set<AppWidgetHostView> sWidgetHostViews = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final ConcurrentHashMap<String, Resources> sProviderResCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, ConcurrentHashMap<Integer, String>> sEntryNameCache = new ConcurrentHashMap<>();

    private static volatile Method sTextClockOnTimeChanged, sOplusClockOnTimeChanged;
    private static volatile boolean sRefreshing;

    private static final class DigitPair { ImageView ten, single; }

    private LauncherClockWidgetHook() {}

    static void init() {
        ReflectCache.hookAll(AppWidgetHostView.class, "applyContent", new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!(p.thisObject instanceof AppWidgetHostView)) return;
                AppWidgetHostView host = (AppWidgetHostView) p.thisObject;
                String pkg = getProviderPackage(host);
                if (!isClockWidgetPackage(pkg)) return;
                sWidgetHostViews.add(host);
                if (!LauncherHook.currentConfig().redFirstClockDigit) return;
                View arg = (p.args != null && p.args.length > 0 && p.args[0] instanceof View) ? (View) p.args[0] : null;
                scanRoot(host, host.getContext(), pkg, true, null);
                if (arg != null && arg != host && arg.getParent() != host) scanRoot(arg, host.getContext(), pkg, true, null);
            }
        });

        XC_MethodHook oplusHook = new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!sRefreshing && p.thisObject instanceof TextView) handleClockTv((TextView) p.thisObject);
            }
        };
        Class<?> otc = LauncherReflect.sOplusTextClockCls;
        if (otc != null) {
            sOplusClockOnTimeChanged = ReflectCache.findMethodOptional(otc, "onTimeChanged");
            ReflectCache.hook(otc, "onTimeChanged", oplusHook);
            ReflectCache.hook(otc, "onAttachedToWindow", oplusHook);
            ReflectCache.hookAll(otc, "refresh", oplusHook);
        }

        XC_MethodHook tcHook = new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!sRefreshing && p.thisObject instanceof TextView && !LauncherReflect.isOplusTextClock(p.thisObject)) {
                    handleClockTv((TextView) p.thisObject);
                }
            }
        };
        sTextClockOnTimeChanged = ReflectCache.findMethodOptional(TextClock.class, "onTimeChanged");
        ReflectCache.hook(TextClock.class, "onTimeChanged", tcHook);
        ReflectCache.hook(TextClock.class, "onAttachedToWindow", tcHook);
        ClockRedDigitHelper.hookTrackedTextViewSetText(() -> LauncherHook.currentConfig().redFirstClockDigit);
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        if (newCfg == null || (oldCfg != null && oldCfg.redFirstClockDigit == newCfg.redFirstClockDigit)) return;
        LauncherHook.postMain(LauncherClockWidgetHook::refreshTrackedWidgets);
    }

    private static void handleClockTv(TextView tv) {
        Object tag = tv.getTag(ClockRedDigitHelper.TAG_CLOCK_HOUR);
        if (tag == Boolean.FALSE) return;
        boolean en = LauncherHook.currentConfig().redFirstClockDigit;
        if (tag == Boolean.TRUE) { ClockRedDigitHelper.applyToTextView(tv, en); return; }
        AppWidgetHostView host = findClockWidgetParent(tv);
        if (host == null) {
            if (tv.isAttachedToWindow()) tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, Boolean.FALSE);
            return;
        }
        sWidgetHostViews.add(host);
        if (!en) return;
        String pkg = getProviderPackage(host);
        if (isHourTextView(tv, pkg, getProviderResources(tv.getContext(), pkg))) {
            tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, Boolean.TRUE);
            sWidgetHourViews.add(tv);
            ClockRedDigitHelper.applyToTextView(tv, true);
        } else {
            tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, Boolean.FALSE);
        }
    }

    private static void refreshTrackedWidgets() {
        boolean en = LauncherHook.currentConfig().redFirstClockDigit;
        Set<TextView> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayList<AppWidgetHostView> hosts;
        synchronized (sWidgetHostViews) { hosts = new ArrayList<>(sWidgetHostViews); }
        for (AppWidgetHostView h : hosts) {
            if (h != null && h.isAttachedToWindow()) scanRoot(h, h.getContext(), getProviderPackage(h), en, visited);
        }
        ArrayList<TextView> views;
        synchronized (sWidgetHourViews) { views = new ArrayList<>(sWidgetHourViews); }
        sRefreshing = true;
        try {
            for (TextView tv : views) {
                if (tv == null || !tv.isAttachedToWindow() || visited.contains(tv)) continue;
                if (!en) invokeOnTimeChanged(tv);
                ClockRedDigitHelper.applyToTextView(tv, en);
            }
        } finally { sRefreshing = false; }
    }

    private static void invokeOnTimeChanged(TextView tv) {
        if (LauncherReflect.isOplusTextClock(tv)) ReflectCache.invoke(sOplusClockOnTimeChanged, tv);
        else if (tv instanceof TextClock) ReflectCache.invoke(sTextClockOnTimeChanged, tv);
    }

    private static void scanRoot(View root, Context ctx, String pkg, boolean en, Set<TextView> visited) {
        if (root == null) return;
        DigitPair local = new DigitPair(), resident = new DigitPair();
        walk(root, pkg, getProviderResources(ctx, pkg), en, local, resident, visited);
        if (local.ten != null || local.single != null) ClockRedDigitHelper.applyToDigitImageViews(local.ten, local.single, en);
        if (resident.ten != null || resident.single != null) ClockRedDigitHelper.applyToDigitImageViews(resident.ten, resident.single, en);
    }

    private static void walk(View v, String pkg, Resources res, boolean en, DigitPair local, DigitPair resident, Set<TextView> visited) {
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            Object tag = tv.getTag(ClockRedDigitHelper.TAG_CLOCK_HOUR);
            boolean isHour = (tag == Boolean.TRUE) || (tag != Boolean.FALSE && isHourTextView(tv, pkg, res));
            if (tag == null) {
                tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, isHour);
                if (isHour) sWidgetHourViews.add(tv);
            }
            if (isHour) {
                if (visited != null) visited.add(tv);
                if (!en) { sRefreshing = true; try { invokeOnTimeChanged(tv); } finally { sRefreshing = false; } }
                ClockRedDigitHelper.applyToTextView(tv, en);
            }
        } else if (v instanceof ImageView) {
            String n = resolveEntryName(v, pkg, res);
            if (n.contains("resident_hour_img_ten")) resident.ten = (ImageView) v;
            else if (n.contains("resident_hour_img_single")) resident.single = (ImageView) v;
            else if (n.contains("hour_img_ten")) local.ten = (ImageView) v;
            else if (n.contains("hour_img_single")) local.single = (ImageView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) walk(vg.getChildAt(i), pkg, res, en, local, resident, visited);
        }
    }

    private static boolean isHourTextView(TextView tv, String pkg, Resources res) {
        String n = resolveEntryName(tv, pkg, res);
        if (!n.isEmpty()) {
            if (n.contains("minute") || n.contains("min_") || n.contains("date") || n.contains("week")
                    || n.contains("city") || n.contains("weather") || n.contains("temp")
                    || n.contains("ampm") || n.contains("am_pm") || n.contains("colon") || n.contains("symbol")) return false;
            if (n.contains("hour") || "clock_time".equals(n) || "time_txt".equals(n) || "digital_clock".equals(n)) return true;
        }
        if (tv instanceof TextClock) {
            TextClock tc = (TextClock) tv;
            CharSequence f24 = tc.getFormat24Hour(), f12 = tc.getFormat12Hour();
            if (hasHourChar(f24) || hasHourChar(f12)) return true;
            if (f24 == null && f12 == null) return ClockRedDigitHelper.findHourPartEndIndex(tv.getText()) > 0;
        }
        return false;
    }

    private static boolean hasHourChar(CharSequence fmt) {
        if (fmt == null) return false;
        for (int i = 0; i < fmt.length(); i++) {
            char c = fmt.charAt(i);
            if (c == 'H' || c == 'h' || c == 'K' || c == 'k') return true;
        }
        return false;
    }

    private static String resolveEntryName(View v, String pkg, Resources providerRes) {
        int id = v.getId();
        if (id == View.NO_ID) return "";
        ConcurrentHashMap<Integer, String> map = sEntryNameCache.computeIfAbsent(
                (pkg != null && !pkg.isEmpty()) ? pkg : "_local", k -> new ConcurrentHashMap<>());
        String cached = map.get(id);
        if (cached != null) return cached;
        String resolved = "";
        if (providerRes != null) {
            try { resolved = providerRes.getResourceEntryName(id).toLowerCase(Locale.ROOT); }
            catch (Resources.NotFoundException ignored) {}
        }
        if (resolved.isEmpty() && v.getResources() != null && v.getResources() != providerRes) {
            try { resolved = v.getResources().getResourceEntryName(id).toLowerCase(Locale.ROOT); }
            catch (Resources.NotFoundException ignored) {}
        }
        if (map.size() < MAX_CACHED_IDS_PER_PKG) map.putIfAbsent(id, resolved);
        return resolved;
    }

    private static Resources getProviderResources(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return null;
        Resources cached = sProviderResCache.get(pkg);
        if (cached != null) return cached;
        try {
            Resources res = ctx.getPackageManager().getResourcesForApplication(pkg);
            if (res != null) sProviderResCache.putIfAbsent(pkg, res);
            return res;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            ReflectCache.logOnce("lclock:res:" + pkg, "getResourcesForApplication err", e);
            return null;
        }
    }

    private static AppWidgetHostView findClockWidgetParent(View v) {
        for (ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) {
            if (p instanceof AppWidgetHostView) {
                AppWidgetHostView h = (AppWidgetHostView) p;
                return isClockWidgetPackage(getProviderPackage(h)) ? h : null;
            }
        }
        return null;
    }

    private static String getProviderPackage(AppWidgetHostView h) {
        AppWidgetProviderInfo info = h != null ? h.getAppWidgetInfo() : null;
        return (info != null && info.provider != null) ? info.provider.getPackageName() : null;
    }

    private static boolean isClockWidgetPackage(String pkg) {
        return "com.coloros.alarmclock".equals(pkg) || "com.oplus.alarmclock".equals(pkg)
                || "com.oneplus.deskclock".equals(pkg) || "com.coloros.weather2".equals(pkg);
    }
}
