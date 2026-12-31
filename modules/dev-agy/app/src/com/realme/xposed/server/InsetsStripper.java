package com.realme.xposed.server;

import android.view.DisplayCutout;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Fast-path InsetsState stripper for SystemBarsServerHook. */
public final class InsetsStripper {

    private static volatile Constructor<?> sCopyCtor;
    private static volatile Field sSourcesField;
    private static volatile Method sRemoveSourceMethod;
    private static volatile Method sPeekSourceMethod;
    private static volatile Method sGetCutoutMethod;
    private static volatile Method sSetCutoutMethod;
    private static volatile Object sNoCutout;

    private static volatile int[] sStatusItypes = {0, 20, 11, 12, 13, 14};
    private static volatile int[] sNavItypes = {1, 18, 21};

    private InsetsStripper() {}

    public static boolean init(ClassLoader cl) {
        Class<?> cls = ReflectCache.findClass(cl, "android.view.InsetsState");
        if (cls == null) return false;
        try {
            Constructor<?> c = cls.getConstructor(cls);
            c.setAccessible(true);
            sCopyCtor = c;
        } catch (NoSuchMethodException e) {
            ReflectCache.logOnce("bars-insets-ctor", "InsetsState copy ctor not found", e);
            return false;
        }
        sSourcesField = ReflectCache.findFieldOptional(cls, "mSources");
        sRemoveSourceMethod = ReflectCache.findMethod(cls, "removeSource", int.class);
        sPeekSourceMethod = ReflectCache.findMethodOptional(cls, "peekSource", int.class);
        sGetCutoutMethod = ReflectCache.findMethodOptional(cls, "getDisplayCutout");
        sSetCutoutMethod = ReflectCache.findMethod(cls, "setDisplayCutout", DisplayCutout.class);
        sNoCutout = ReflectCache.getStaticObject(ReflectCache.findField(DisplayCutout.class, "NO_CUTOUT"));

        sStatusItypes = new int[]{
                readInt(cls, "ITYPE_STATUS_BAR", 0),
                readInt(cls, "ITYPE_TOP_TAPPABLE_ELEMENT", 20),
                readInt(cls, "ITYPE_LEFT_DISPLAY_CUTOUT", 11),
                readInt(cls, "ITYPE_TOP_DISPLAY_CUTOUT", 12),
                readInt(cls, "ITYPE_RIGHT_DISPLAY_CUTOUT", 13),
                readInt(cls, "ITYPE_BOTTOM_DISPLAY_CUTOUT", 14)
        };
        sNavItypes = new int[]{
                readInt(cls, "ITYPE_NAVIGATION_BAR", 1),
                readInt(cls, "ITYPE_BOTTOM_MANDATORY_GESTURES", 18),
                readInt(cls, "ITYPE_BOTTOM_TAPPABLE_ELEMENT", 21)
        };
        return true;
    }

    public static Object stripIfNeeded(Object orig, boolean hideStatus, boolean hideNav) {
        if (orig == null) return null;
        Object raw = sSourcesField != null ? ReflectCache.getObject(sSourcesField, orig) : null;
        if (raw instanceof Object[]) {
            Object[] srcs = (Object[]) raw;
            if (!((hideStatus && (hasAny(srcs, sStatusItypes) || hasCutout(orig)))
                    || (hideNav && hasAny(srcs, sNavItypes)))) {
                return orig;
            }
            Object copy = copyState(orig);
            if (copy == null) return orig;
            Object copyRaw = ReflectCache.getObject(sSourcesField, copy);
            if (copyRaw instanceof Object[]) {
                Object[] copySrcs = (Object[]) copyRaw;
                if (hideStatus) {
                    clearAll(copySrcs, sStatusItypes);
                    if (sNoCutout != null && hasCutout(copy)) ReflectCache.invoke(sSetCutoutMethod, copy, sNoCutout);
                }
                if (hideNav) clearAll(copySrcs, sNavItypes);
                return copy;
            }
        }
        return stripViaMethods(orig, hideStatus, hideNav);
    }

    private static Object stripViaMethods(Object orig, boolean hideStatus, boolean hideNav) {
        boolean need = (hideStatus && (hasCutout(orig) || hasAnyPeek(orig, sStatusItypes)))
                || (hideNav && hasAnyPeek(orig, sNavItypes));
        if (!need) return orig;
        Object copy = copyState(orig);
        if (copy == null) return orig;
        if (hideStatus) {
            for (int t : sStatusItypes) ReflectCache.invoke(sRemoveSourceMethod, copy, t);
            if (sNoCutout != null) ReflectCache.invoke(sSetCutoutMethod, copy, sNoCutout);
        }
        if (hideNav) {
            for (int t : sNavItypes) ReflectCache.invoke(sRemoveSourceMethod, copy, t);
        }
        return copy;
    }

    private static boolean hasAny(Object[] srcs, int[] types) {
        for (int t : types) if (t >= 0 && t < srcs.length && srcs[t] != null) return true;
        return false;
    }

    private static void clearAll(Object[] srcs, int[] types) {
        for (int t : types) if (t >= 0 && t < srcs.length) srcs[t] = null;
    }

    private static boolean hasAnyPeek(Object state, int[] types) {
        if (sPeekSourceMethod == null) return true;
        for (int t : types) if (ReflectCache.invoke(sPeekSourceMethod, state, t) != null) return true;
        return false;
    }

    private static boolean hasCutout(Object state) {
        if (sGetCutoutMethod == null) return true;
        Object c = ReflectCache.invoke(sGetCutoutMethod, state);
        return c != null && c != sNoCutout && !c.equals(sNoCutout);
    }

    private static Object copyState(Object orig) {
        try { return sCopyCtor != null ? sCopyCtor.newInstance(orig) : null; }
        catch (ReflectiveOperationException | RuntimeException e) {
            ReflectCache.logOnce("bars-insets-copy", "InsetsState copy failed", e);
            return null;
        }
    }

    private static int readInt(Class<?> cls, String name, int fallback) {
        Field f = ReflectCache.findFieldOptional(cls, name);
        return f != null ? ReflectCache.getInt(f, null, fallback) : fallback;
    }
}
