package com.realme.xposed.common;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import com.realme.config.ConfigStore;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Shared Xposed reflection, checked hooking, bounded one-time logging, and proxy helpers. */
public final class ReflectCache {

    public static final String TAG = ConfigStore.TAG;
    private static final int MAX_LOG_KEYS = 256;
    private static final Set<String> LOGGED_KEYS = ConcurrentHashMap.newKeySet();

    public interface ProxyHandler { Object handle(Object[] args) throws Throwable; }

    private ReflectCache() {}

    public static void logOnce(String key, String msg, Throwable t) {
        if (key != null && (LOGGED_KEYS.size() >= MAX_LOG_KEYS || !LOGGED_KEYS.add(key))) return;
        XposedBridge.log(TAG + ": " + msg + (t != null ? (" err=" + t) : ""));
    }

    public static Class<?> findClass(ClassLoader cl, String name) {
        Class<?> cls = findClassOptional(cl, name);
        if (cls == null && name != null) logOnce("cls:" + name, "Class not found: " + name, null);
        return cls;
    }

    public static Class<?> findClassOptional(ClassLoader cl, String name) {
        return (name == null || name.isEmpty()) ? null : XposedHelpers.findClassIfExists(name, cl);
    }

    public static Field findField(Class<?> cls, String name) {
        Field f = findFieldOptional(cls, name);
        if (f == null && cls != null) logOnce("fld:" + cls.getName() + "#" + name, "Field not found: " + cls.getName() + "#" + name, null);
        return f;
    }

    public static Field findFieldOptional(Class<?> cls, String name) {
        if (cls == null || name == null || name.isEmpty()) return null;
        Field f = XposedHelpers.findFieldIfExists(cls, name);
        if (f != null) f.setAccessible(true);
        return f;
    }

    public static Method findMethod(Class<?> cls, String name, Class<?>... params) {
        Method m = findMethodOptional(cls, name, params);
        if (m == null && cls != null) {
            logOnce("mth:" + cls.getName() + "#" + name + "/" + params.length,
                    "Method not found: " + cls.getName() + "#" + name, null);
        }
        return m;
    }

    public static Method findMethodOptional(Class<?> cls, String name, Class<?>... params) {
        if (cls == null || name == null || name.isEmpty()) return null;
        for (Class<?> cur = cls; cur != null; cur = cur.getSuperclass()) {
            Method m = XposedHelpers.findMethodExactIfExists(cur, name, (Object[]) params);
            if (m != null) {
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    public static XC_MethodHook.Unhook hook(ClassLoader cl, String className, String methodName, Object... args) {
        return hook(findClass(cl, className), methodName, args);
    }

    public static XC_MethodHook.Unhook hook(Class<?> cls, String methodName, Object... args) {
        if (cls == null || methodName == null || methodName.isEmpty()) return null;
        try {
            XC_MethodHook.Unhook u = XposedHelpers.findAndHookMethod(cls, methodName, args);
            if (u == null) logOnce("hook:" + cls.getName() + "#" + methodName, "Hook null: " + cls.getName() + "#" + methodName, null);
            return u;
        } catch (Throwable t) {
            logOnce("hook:" + cls.getName() + "#" + methodName, "Hook failed: " + cls.getName() + "#" + methodName, t);
            return null;
        }
    }

    public static Set<XC_MethodHook.Unhook> hookAll(Class<?> cls, String methodName, XC_MethodHook cb) {
        if (cls == null || methodName == null || cb == null) return Collections.emptySet();
        try {
            Set<XC_MethodHook.Unhook> u = XposedBridge.hookAllMethods(cls, methodName, cb);
            if (u == null || u.isEmpty()) {
                logOnce("hookAll:" + cls.getName() + "#" + methodName, "hookAll matched 0: " + cls.getName() + "#" + methodName, null);
                return Collections.emptySet();
            }
            return u;
        } catch (Throwable t) {
            logOnce("hookAll:" + cls.getName() + "#" + methodName, "hookAll failed: " + cls.getName() + "#" + methodName, t);
            return Collections.emptySet();
        }
    }

    public static Set<XC_MethodHook.Unhook> hookAllCtors(Class<?> cls, XC_MethodHook cb) {
        if (cls == null || cb == null) return Collections.emptySet();
        try {
            Set<XC_MethodHook.Unhook> u = XposedBridge.hookAllConstructors(cls, cb);
            return u != null ? u : Collections.emptySet();
        } catch (Throwable t) {
            logOnce("hookCtor:" + cls.getName(), "hookAllCtors failed: " + cls.getName(), t);
            return Collections.emptySet();
        }
    }

    public static Object getObject(Field f, Object target) {
        if (f == null || target == null) return null;
        try { return f.get(target); }
        catch (IllegalAccessException | RuntimeException e) {
            logOnce("get:" + f.getName(), "Field get failed: " + f.getName(), e);
            return null;
        }
    }

    public static Object getStaticObject(Field f) {
        if (f == null) return null;
        try { return f.get(null); }
        catch (IllegalAccessException | RuntimeException e) {
            logOnce("getS:" + f.getName(), "Static field get failed: " + f.getName(), e);
            return null;
        }
    }

    public static boolean getBoolean(Field f, Object target, boolean def) {
        if (f == null || target == null) return def;
        try { return f.getBoolean(target); }
        catch (IllegalAccessException | RuntimeException e) {
            logOnce("getB:" + f.getName(), "Field getBoolean failed: " + f.getName(), e);
            return def;
        }
    }

    public static int getInt(Field f, Object target, int def) {
        if (f == null) return def;
        try { return f.getInt(target); }
        catch (IllegalAccessException | RuntimeException e) {
            logOnce("getI:" + f.getName(), "Field getInt failed: " + f.getName(), e);
            return def;
        }
    }

    public static void setBoolean(Field f, Object target, boolean val) {
        if (f == null || target == null) return;
        try { f.setBoolean(target, val); }
        catch (IllegalAccessException | RuntimeException e) {
            logOnce("setB:" + f.getName(), "Field setBoolean failed: " + f.getName(), e);
        }
    }

    public static Object invoke(Method m, Object target, Object... args) {
        if (m == null) return null;
        try { return m.invoke(target, args); }
        catch (IllegalAccessException | InvocationTargetException | RuntimeException e) {
            Throwable cause = (e instanceof InvocationTargetException && e.getCause() != null) ? e.getCause() : e;
            logOnce("inv:" + m.getDeclaringClass().getSimpleName() + "#" + m.getName(),
                    "Invoke failed: " + m.getName(), cause);
            return null;
        }
    }

    public static Object singleMethodProxy(ClassLoader cl, Class<?> iface, String methodName, ProxyHandler handler) {
        if (iface == null || methodName == null || handler == null) return null;
        return Proxy.newProxyInstance(cl != null ? cl : iface.getClassLoader(), new Class<?>[]{iface},
                (proxy, method, args) -> {
                    if (Object.class.equals(method.getDeclaringClass())) {
                        if ("equals".equals(method.getName())) return args != null && args.length > 0 && proxy == args[0];
                        if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                        return iface.getSimpleName() + "$Proxy@" + Integer.toHexString(System.identityHashCode(proxy));
                    }
                    if (methodName.equals(method.getName())) {
                        try {
                            Object r = handler.handle(args);
                            if (r != null) return r;
                        } catch (Throwable t) {
                            logOnce("proxy:" + iface.getSimpleName() + "#" + methodName, "Proxy err", t);
                        }
                    }
                    Class<?> rt = method.getReturnType();
                    if (!rt.isPrimitive() || rt == void.class) return null;
                    if (rt == boolean.class) return Boolean.FALSE;
                    if (rt == long.class) return 0L;
                    if (rt == float.class) return 0f;
                    if (rt == double.class) return 0d;
                    return 0;
                });
    }
}
