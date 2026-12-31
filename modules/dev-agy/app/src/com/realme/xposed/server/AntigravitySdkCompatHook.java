package com.realme.xposed.server;

import android.util.Pair;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Method;

/**
 * Allows installing and loading the genuine, unmodified Google-signed
 * com.google.android.apps.antigravity (minSdk=34, DEX 039/035, API<=24 native libs)
 * on RMX3370RU EX01 (Android 13 / API 33) without re-signing.
 */
public final class AntigravitySdkCompatHook {

    private static final String TARGET_PKG = "com.google.android.apps.antigravity";

    private static final ThreadLocal<Boolean> sInApkLite = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sAllowApi34 = new ThreadLocal<>();

    private static volatile Method sGetPackageNameMethod;
    private static volatile Method sParseResultIsErrorMethod;
    private static volatile Method sParseResultGetResultMethod;

    private AntigravitySdkCompatHook() {}

    public static void init(ClassLoader cl) {
        Class<?> fppu = ReflectCache.findClass(cl, "android.content.pm.parsing.FrameworkParsingPackageUtils");
        Class<?> alpu = ReflectCache.findClass(cl, "android.content.pm.parsing.ApkLiteParseUtils");
        Class<?> ppu = ReflectCache.findClass(cl, "com.android.server.pm.pkg.parsing.ParsingPackageUtils");
        if (fppu == null || alpu == null || ppu == null) return;

        ReflectCache.hookAll(ppu, "parseUsesSdk", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                sAllowApi34.remove();
                if (param.args == null || param.args.length < 2 || param.args[1] == null) return;
                Method m = sGetPackageNameMethod;
                if (m == null) {
                    m = ReflectCache.findMethod(param.args[1].getClass(), "getPackageName");
                    sGetPackageNameMethod = m;
                }
                if (TARGET_PKG.equals(ReflectCache.invoke(m, param.args[1]))) {
                    sAllowApi34.set(Boolean.TRUE);
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                sAllowApi34.remove();
            }
        });

        ReflectCache.hookAll(alpu, "parseApkLite", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args != null && param.args.length == 5) {
                    sInApkLite.set(Boolean.TRUE);
                    sAllowApi34.remove();
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args != null && param.args.length == 5) {
                    sInApkLite.remove();
                    sAllowApi34.remove();
                }
            }
        });

        ReflectCache.hookAll(alpu, "parsePackageSplitNames", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!Boolean.TRUE.equals(sInApkLite.get())) return;
                Object res = param.getResult();
                if (res == null) return;
                Method isErr = sParseResultIsErrorMethod;
                Method getRes = sParseResultGetResultMethod;
                if (isErr == null || getRes == null) {
                    getRes = ReflectCache.findMethod(res.getClass(), "getResult");
                    isErr = ReflectCache.findMethod(res.getClass(), "isError");
                    sParseResultGetResultMethod = getRes;
                    sParseResultIsErrorMethod = isErr;
                }
                if (Boolean.TRUE.equals(ReflectCache.invoke(isErr, res))) return;
                Object val = ReflectCache.invoke(getRes, res);
                if (val instanceof Pair && TARGET_PKG.equals(((Pair<?, ?>) val).first)) {
                    sAllowApi34.set(Boolean.TRUE);
                }
            }
        });

        ReflectCache.hookAll(fppu, "computeMinSdkVersion", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!Boolean.TRUE.equals(sAllowApi34.get())) return;
                Object[] a = param.args;
                if (a != null && a.length >= 3
                        && a[0] instanceof Integer && ((Integer) a[0]) == 34
                        && a[1] == null
                        && a[2] instanceof Integer && ((Integer) a[2]) == 33) {
                    a[0] = Integer.valueOf(33);
                }
            }
        });
    }
}
