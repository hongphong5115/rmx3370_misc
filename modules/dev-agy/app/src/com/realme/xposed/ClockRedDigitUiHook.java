package com.realme.xposed;

import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XCallback;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Highlights the first hour digit in OnePlus Red (#FFEB0028) across StatusBar, QS, Lockscreen, and AOD clocks. */
final class ClockRedDigitUiHook {

    private interface ClockAdapter {
        void apply(Object target, boolean enabled);
        default void onDisableRefresh(Object target) {}
    }

    private static volatile boolean sEnabled = false;
    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());
    private static final Map<Object, ClockAdapter> sTracked = Collections.synchronizedMap(new WeakHashMap<>());

    private static volatile Class<?> sClockClass;
    private static volatile Method sClockUpdateMethod, sRedTextRefreshMethod, sSingleUpdateTimeMethod;
    private static volatile Method sDualUpdateLocatedMethod, sDualUpdateResidentMethod;
    private static volatile Field sSingleTimeHourField, sRedSingleTvHourField;
    private static volatile Field sDualLocatedHourField, sDualResidentHourField;
    private static volatile Field sRedDualLocateHourField, sRedDualResidentHourField;
    private static volatile Field sAodDefaultHourField, sAodDefaultCustomField;
    private static volatile Field sAodHorizHour1Field, sAodHorizHour2Field, sAodVertHour1Field, sAodVertHour2Field;

    private static final ClockAdapter ADAPTER_STATUS = new ClockAdapter() {
        @Override public void apply(Object t, boolean en) { if (t instanceof TextView) trackAndApply((TextView) t, en); }
        @Override public void onDisableRefresh(Object t) { if (sClockClass != null && sClockClass.isInstance(t)) ReflectCache.invoke(sClockUpdateMethod, t); }
    };
    private static final ClockAdapter ADAPTER_RED_TEXT = new ClockAdapter() {
        @Override public void apply(Object t, boolean en) { if (t instanceof TextView) trackAndApply((TextView) t, en); }
        @Override public void onDisableRefresh(Object t) { ReflectCache.invoke(sRedTextRefreshMethod, t); }
    };
    private static final ClockAdapter ADAPTER_SINGLE = new ClockAdapter() {
        @Override public void apply(Object t, boolean en) { trackAndApply(readTv(sSingleTimeHourField, t), en); }
        @Override public void onDisableRefresh(Object t) { ReflectCache.invoke(sSingleUpdateTimeMethod, t); }
    };
    private static final ClockAdapter ADAPTER_RED_SINGLE = (t, en) -> trackAndApply(readTv(sRedSingleTvHourField, t), en);
    private static final ClockAdapter ADAPTER_DUAL = new ClockAdapter() {
        @Override public void apply(Object t, boolean en) {
            trackAndApply(readTv(sDualLocatedHourField, t), en);
            trackAndApply(readTv(sDualResidentHourField, t), en);
        }
        @Override public void onDisableRefresh(Object t) {
            ReflectCache.invoke(sDualUpdateLocatedMethod, t);
            ReflectCache.invoke(sDualUpdateResidentMethod, t);
        }
    };
    private static final ClockAdapter ADAPTER_RED_DUAL = (t, en) -> {
        trackAndApply(readTv(sRedDualLocateHourField, t), en);
        trackAndApply(readTv(sRedDualResidentHourField, t), en);
    };
    private static final ClockAdapter ADAPTER_AOD_DEFAULT = (t, en) -> {
        trackAndApply(readTv(sAodDefaultHourField, t), en);
        trackAndApply(readTv(sAodDefaultCustomField, t), en);
        ClockRedDigitHelper.applyToDigitImageViews(readIv(sAodHorizHour1Field, t), readIv(sAodHorizHour2Field, t), en);
        ClockRedDigitHelper.applyToDigitImageViews(readIv(sAodVertHour1Field, t), readIv(sAodVertHour2Field, t), en);
    };

    private ClockRedDigitUiHook() {}

    static void init(ClassLoader cl) {
        ClockRedDigitHelper.hookTrackedTextViewSetText(() -> sEnabled);
        hookStatusBarAndQs(cl);
        hookLockscreen(cl);
        hookAod(cl);
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        boolean next = newCfg != null && newCfg.redFirstClockDigit;
        if (sEnabled == next) return;
        sEnabled = next;
        sMainHandler.post(ClockRedDigitUiHook::refreshTracked);
    }

    private static void hookStatusBarAndQs(ClassLoader cl) {
        Class<?> ext = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_BASE_CLOCK_EXT);
        if (ext != null) {
            ReflectCache.hookAll(ext, "setTextWithRedOneStyle", new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length > 0 && p.args[0] instanceof TextView) {
                        TextView tv = (TextView) p.args[0];
                        registerTvOnce(tv, ADAPTER_STATUS);
                        ClockRedDigitHelper.applyToTextView(tv, sEnabled);
                    }
                }
            });
        }
        Class<?> clockCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_CLOCK);
        if (clockCls != null) {
            sClockClass = clockCls;
            sClockUpdateMethod = ReflectCache.findMethodOptional(clockCls, "updateClock");
            XC_MethodHook hook = new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.thisObject instanceof TextView) {
                        TextView tv = (TextView) p.thisObject;
                        registerTvOnce(tv, ADAPTER_STATUS);
                        if (sEnabled) ClockRedDigitHelper.applyToTextView(tv, true);
                    }
                }
            };
            ReflectCache.hookAll(clockCls, "updateClock", hook);
            ReflectCache.hookAll(clockCls, "onDarkChanged", hook);
        }
    }

    private static void hookLockscreen(ClassLoader cl) {
        Class<?> redText = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_RED_TEXT_CLOCK);
        if (redText != null) {
            sRedTextRefreshMethod = ReflectCache.findMethodOptional(redText, "refreshTime");
            hookDeclared(redText, new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.thisObject instanceof TextView) {
                        TextView tv = (TextView) p.thisObject;
                        registerTvOnce(tv, ADAPTER_RED_TEXT);
                        ClockRedDigitHelper.applyToTextView(tv, sEnabled);
                    }
                }
            }, null, "onTimeChanged", "refreshTime", "onVisibilityAggregated", "onAttachedToWindow");
        }
        Class<?> single = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_SINGLE_CLOCK_VIEW);
        if (single != null) {
            sSingleTimeHourField = ReflectCache.findField(single, "mTimeHour");
            sSingleUpdateTimeMethod = ReflectCache.findMethodOptional(single, "updateTime");
            hookDeclared(single, adapterHook(single, ADAPTER_SINGLE), null,
                    "onFinishInflate", "onAttachedToWindow", "updateStandardTime", "updateTime", "refresh", "setTextColor");
        }
        Class<?> redSingle = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_RED_SINGLE_CLOCK_VIEW);
        if (redSingle != null) {
            sRedSingleTvHourField = ReflectCache.findField(redSingle, "mTvHour");
            hookDeclared(redSingle, adapterHook(redSingle, ADAPTER_RED_SINGLE), null,
                    "onFinishInflate", "onAttachedToWindow", "refresh", "setTextColor");
        }
        Class<?> dual = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_DUAL_CLOCK_VIEW);
        if (dual != null) {
            sDualLocatedHourField = ReflectCache.findField(dual, "mLocatedTimeHour");
            sDualResidentHourField = ReflectCache.findField(dual, "mResidentTimeHour");
            sDualUpdateLocatedMethod = ReflectCache.findMethodOptional(dual, "updateLocatedTime");
            sDualUpdateResidentMethod = ReflectCache.findMethodOptional(dual, "updateResidentTime");
            hookDeclared(dual, adapterHook(dual, ADAPTER_DUAL),
                    new String[]{"lambda$updateLocatedTime", "lambda$updateResidentTime"},
                    "onFinishInflate", "onAttachedToWindow", "updateLocatedTime", "updateResidentTime", "setTextColor");
        }
        Class<?> redDual = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_RED_DUAL_CLOCK_VIEW);
        if (redDual != null) {
            sRedDualLocateHourField = ReflectCache.findField(redDual, "mTvHorizontalLocateClockHour");
            sRedDualResidentHourField = ReflectCache.findField(redDual, "mTvHorizontalResidentClockHour");
            hookDeclared(redDual, adapterHook(redDual, ADAPTER_RED_DUAL), null,
                    "onFinishInflate", "onAttachedToWindow", "updateLocateTime", "updateResidentTime", "setTextColor");
        }
    }

    private static void hookAod(ClassLoader cl) {
        Class<?> def = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SYSUI_AOD_DEFAULT_CLOCK_VIEW);
        if (def != null) {
            sAodDefaultHourField = ReflectCache.findFieldOptional(def, "mHour");
            sAodDefaultCustomField = ReflectCache.findFieldOptional(def, "mCustomClockView");
            sAodHorizHour1Field = ReflectCache.findFieldOptional(def, "mHorizontalHourOne");
            sAodHorizHour2Field = ReflectCache.findFieldOptional(def, "mHorizontalHourTwo");
            sAodVertHour1Field = ReflectCache.findFieldOptional(def, "mVerticalHourOne");
            sAodVertHour2Field = ReflectCache.findFieldOptional(def, "mVerticalHourTwo");
            hookDeclared(def, adapterHook(def, ADAPTER_AOD_DEFAULT), null,
                    "updateDefaultClock", "updateGlobalHorizontalTime", "updateGlobalVerticalTime", "updateTime");
        }
        for (String name : ColorOs13Symbols.SYSUI_AOD_STYLE_CLOCK_CLASSES) {
            Class<?> style = ReflectCache.findClassOptional(cl, name);
            if (style == null) continue;
            Field h1 = ReflectCache.findFieldOptional(style, "mClockHour1");
            Field h2 = ReflectCache.findFieldOptional(style, "mClockHour2");
            ClockAdapter ad = (t, en) -> ClockRedDigitHelper.applyToDigitImageViews(readIv(h1, t), readIv(h2, t), en);
            ReflectCache.hookAll(style, "refreshTime", adapterHook(style, ad));
        }
    }

    private static XC_MethodHook adapterHook(Class<?> expected, ClockAdapter ad) {
        return new XC_MethodHook(XCallback.PRIORITY_HIGHEST) {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object target = expected.isInstance(p.thisObject) ? p.thisObject : null;
                if (target == null && p.args != null) {
                    for (Object a : p.args) if (expected.isInstance(a)) { target = a; break; }
                }
                if (target != null) { sTracked.put(target, ad); ad.apply(target, sEnabled); }
            }
        };
    }

    private static void hookDeclared(Class<?> cls, XC_MethodHook hook, String[] prefixes, String... names) {
        Set<String> set = new HashSet<>(Arrays.asList(names));
        for (Method m : cls.getDeclaredMethods()) {
            String n = m.getName();
            boolean match = set.contains(n);
            if (!match && prefixes != null) {
                for (String p : prefixes) if (n.startsWith(p)) { match = true; break; }
            }
            if (match) {
                try { XposedBridge.hookMethod(m, hook); }
                catch (Throwable t) { ReflectCache.logOnce("clk-hook:" + cls.getSimpleName() + "#" + n, "Clock hook err", t); }
            }
        }
    }

    private static void registerTvOnce(TextView tv, ClockAdapter ad) {
        if (tv.getTag(ClockRedDigitHelper.TAG_CLOCK_HOUR) != Boolean.TRUE) {
            tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, Boolean.TRUE);
            sTracked.put(tv, ad);
        }
    }

    private static void trackAndApply(TextView tv, boolean enabled) {
        if (tv == null) return;
        if (tv.getTag(ClockRedDigitHelper.TAG_CLOCK_HOUR) != Boolean.TRUE) {
            tv.setTag(ClockRedDigitHelper.TAG_CLOCK_HOUR, Boolean.TRUE);
        }
        ClockRedDigitHelper.applyToTextView(tv, enabled);
    }

    private static void refreshTracked() {
        boolean en = sEnabled;
        ArrayList<Map.Entry<Object, ClockAdapter>> snap;
        synchronized (sTracked) { snap = new ArrayList<>(sTracked.entrySet()); }
        for (Map.Entry<Object, ClockAdapter> e : snap) {
            if (e.getKey() == null || e.getValue() == null) continue;
            try {
                if (!en) e.getValue().onDisableRefresh(e.getKey());
                e.getValue().apply(e.getKey(), en);
            } catch (RuntimeException ex) {
                ReflectCache.logOnce("clk-refresh", "Clock refresh err", ex);
            }
        }
    }

    private static TextView readTv(Field f, Object o) { Object v = ReflectCache.getObject(f, o); return v instanceof TextView ? (TextView) v : null; }
    private static ImageView readIv(Field f, Object o) { Object v = ReflectCache.getObject(f, o); return v instanceof ImageView ? (ImageView) v : null; }
}
