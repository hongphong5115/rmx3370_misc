package com.realme.xposed;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Shared cached reflection handles for EX01 OplusLauncher hooks. */
final class LauncherReflect {

    static volatile Class<?> sLauncherCls, sVersionInfoCls, sCommonUtilsCls;
    static volatile Class<?> sBottomContainerCls, sBottomImplCls, sHostViewCls;
    static volatile Class<?> sBottomSearchMgrCls, sOplusTextClockCls;

    private static volatile Field sBottomMgrInstanceField, sIsSearchBoxHostField;
    private static volatile Method sCommonGetAppWidgetIdMethod, sCommonDeleteAppWidgetIdMethod;
    private static volatile Method sMgrFeatureSupportMethod, sMgrGetBottomViewMethod, sMgrGetBottomSearchHeightMethod;

    private LauncherReflect() {}

    static void init(ClassLoader cl) {
        sLauncherCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_LAUNCHER3);
        sVersionInfoCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_VERSION_INFO);
        sCommonUtilsCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_COMMON_UTILS);
        sBottomContainerCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_BOTTOM_CONTAINER);
        sBottomImplCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_BOTTOM_IMPL);
        sHostViewCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_HOST_VIEW);
        sBottomSearchMgrCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_BOTTOM_SEARCH_MGR);
        sOplusTextClockCls = ReflectCache.findClass(cl, ColorOs13Symbols.LAUNCHER_OPLUS_TEXT_CLOCK);

        sBottomMgrInstanceField = ReflectCache.findField(sBottomSearchMgrCls, "INSTANCE");
        sIsSearchBoxHostField = ReflectCache.findField(sHostViewCls, "mIsSearchBoxWidgetView");
        sCommonGetAppWidgetIdMethod = ReflectCache.findMethod(sCommonUtilsCls, "getAppWidgetId", Context.class);
        sCommonDeleteAppWidgetIdMethod = ReflectCache.findMethod(sCommonUtilsCls, "deleteAppWidgetId", Context.class);
        sMgrFeatureSupportMethod = ReflectCache.findMethod(sBottomSearchMgrCls, "featureSupport");
        sMgrGetBottomViewMethod = ReflectCache.findMethod(sBottomSearchMgrCls, "getBottomView");
        for (Class<?> arg : new Class<?>[]{Context.class, sLauncherCls, Activity.class}) {
            if (arg == null) continue;
            Method m = ReflectCache.findMethodOptional(sBottomSearchMgrCls, "getBottomSearchHeight", arg);
            if (m != null) { sMgrGetBottomSearchHeightMethod = m; break; }
        }
    }

    static int getBottomAppWidgetId(Context ctx) {
        Object res = (ctx != null && sCommonGetAppWidgetIdMethod != null)
                ? ReflectCache.invoke(sCommonGetAppWidgetIdMethod, null, ctx) : null;
        return (res instanceof Integer) ? (Integer) res : -1;
    }

    static void deleteBottomAppWidgetId(Context ctx) {
        if (ctx != null) ReflectCache.invoke(sCommonDeleteAppWidgetIdMethod, null, ctx);
    }

    static int getBottomSearchExtraHeight(Object launcher) {
        if (!(launcher instanceof Context)) return 0;
        Object inst = ReflectCache.getStaticObject(sBottomMgrInstanceField);
        if (inst == null || sMgrGetBottomSearchHeightMethod == null
                || !Boolean.TRUE.equals(ReflectCache.invoke(sMgrFeatureSupportMethod, inst))
                || ReflectCache.invoke(sMgrGetBottomViewMethod, inst) == null) return 0;
        Object h = ReflectCache.invoke(sMgrGetBottomSearchHeightMethod, inst, launcher);
        return (h instanceof Integer) ? Math.max(0, (Integer) h) : 0;
    }

    static boolean isSearchBoxHostView(Object obj) {
        if (!(obj instanceof ViewGroup)) return false;
        if (sIsSearchBoxHostField != null && ReflectCache.getBoolean(sIsSearchBoxHostField, obj, false)) return true;
        return sBottomContainerCls != null && sBottomContainerCls.isInstance(((View) obj).getParent());
    }

    static boolean isOplusTextClock(Object obj) {
        return sOplusTextClockCls != null && sOplusTextClockCls.isInstance(obj);
    }
}
