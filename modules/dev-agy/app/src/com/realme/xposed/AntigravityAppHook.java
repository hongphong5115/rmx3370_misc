package com.realme.xposed;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.SparseIntArray;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.CursorAnchorInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runtime API 34 -> API 33 shims for com.google.android.apps.antigravity
 * (v1000000144) on RMX3370RU EX01 (Android 13 / API 33).
 */
final class AntigravityAppHook {

    static final String PKG_ANTIGRAVITY = "com.google.android.apps.antigravity";

    /** Official Google Material 3 baseline palette for Android 14+ system dynamic color IDs (0x0106005e..0x010600c1). */
    private static final SparseIntArray M3_COLORS = new SparseIntArray(80);
    static {
        // Light palette (0x0106005e..0x0106007b)
        M3_COLORS.put(0x0106005e, 0xFFD3E3FD); // light_primary_container
        M3_COLORS.put(0x0106005f, 0xFF041E49); // light_on_primary_container
        M3_COLORS.put(0x01060060, 0xFF0B57D0); // light_primary / dark_inverse_primary
        M3_COLORS.put(0x01060061, 0xFFFFFFFF); // light_on_primary
        M3_COLORS.put(0x01060062, 0xFFC2E7FF); // light_secondary_container
        M3_COLORS.put(0x01060063, 0xFF001D35); // light_on_secondary_container
        M3_COLORS.put(0x01060064, 0xFF00639B); // light_secondary
        M3_COLORS.put(0x01060065, 0xFFFFFFFF); // light_on_secondary
        M3_COLORS.put(0x01060066, 0xFFC4EED0); // light_tertiary_container
        M3_COLORS.put(0x01060067, 0xFF072711); // light_on_tertiary_container
        M3_COLORS.put(0x01060068, 0xFF146C2E); // light_tertiary
        M3_COLORS.put(0x01060069, 0xFFFFFFFF); // light_on_tertiary
        M3_COLORS.put(0x0106006a, 0xFFFFFFFF); // light_background
        M3_COLORS.put(0x0106006b, 0xFF1F1F1F); // light_on_background
        M3_COLORS.put(0x0106006c, 0xFFFFFFFF); // light_surface / dark_inverse_surface
        M3_COLORS.put(0x0106006d, 0xFF1F1F1F); // light_on_surface / dark_inverse_on_surface
        M3_COLORS.put(0x0106006e, 0xFFF8FAFD); // light_surface_container_low
        M3_COLORS.put(0x0106006f, 0xFFFFFFFF); // light_surface_container_lowest
        M3_COLORS.put(0x01060070, 0xFFF0F4F9); // light_surface_container
        M3_COLORS.put(0x01060071, 0xFFE9EEF6); // light_surface_container_high
        M3_COLORS.put(0x01060072, 0xFFDDE3EA); // light_surface_container_highest
        M3_COLORS.put(0x01060073, 0xFFFFFFFF); // light_surface_bright
        M3_COLORS.put(0x01060074, 0xFFD3DBE5); // light_surface_dim
        M3_COLORS.put(0x01060075, 0xFFE1E3E1); // light_surface_variant
        M3_COLORS.put(0x01060076, 0xFF444746); // light_on_surface_variant
        M3_COLORS.put(0x01060077, 0xFF747775); // light_outline
        M3_COLORS.put(0x01060078, 0xFFB3261E); // light_error
        M3_COLORS.put(0x01060079, 0xFFFFFFFF); // light_on_error
        M3_COLORS.put(0x0106007a, 0xFFF9DEDC); // light_error_container
        M3_COLORS.put(0x0106007b, 0xFF410E0B); // light_on_error_container
        // Dark palette (0x01060089..0x010600a6)
        M3_COLORS.put(0x01060089, 0xFF0842A0); // dark_primary_container
        M3_COLORS.put(0x0106008a, 0xFFD3E3FD); // dark_on_primary_container
        M3_COLORS.put(0x0106008b, 0xFFA8C7FA); // dark_primary / light_inverse_primary
        M3_COLORS.put(0x0106008c, 0xFF062E6F); // dark_on_primary
        M3_COLORS.put(0x0106008d, 0xFF004A77); // dark_secondary_container
        M3_COLORS.put(0x0106008e, 0xFFC2E7FF); // dark_on_secondary_container
        M3_COLORS.put(0x0106008f, 0xFF7FCFFF); // dark_secondary
        M3_COLORS.put(0x01060090, 0xFF003355); // dark_on_secondary
        M3_COLORS.put(0x01060091, 0xFF0F5223); // dark_tertiary_container
        M3_COLORS.put(0x01060092, 0xFFC4EED0); // dark_on_tertiary_container
        M3_COLORS.put(0x01060093, 0xFF6DD58C); // dark_tertiary
        M3_COLORS.put(0x01060094, 0xFF0A3818); // dark_on_tertiary
        M3_COLORS.put(0x01060095, 0xFF131314); // dark_background
        M3_COLORS.put(0x01060096, 0xFFE3E3E3); // dark_on_background
        M3_COLORS.put(0x01060097, 0xFF131314); // dark_surface / light_inverse_surface
        M3_COLORS.put(0x01060098, 0xFFE3E3E3); // dark_on_surface / light_inverse_on_surface
        M3_COLORS.put(0x01060099, 0xFF1B1B1C); // dark_surface_container_low
        M3_COLORS.put(0x0106009a, 0xFF0E0E0F); // dark_surface_container_lowest
        M3_COLORS.put(0x0106009b, 0xFF1E1F20); // dark_surface_container
        M3_COLORS.put(0x0106009c, 0xFF282A2C); // dark_surface_container_high
        M3_COLORS.put(0x0106009d, 0xFF333537); // dark_surface_container_highest
        M3_COLORS.put(0x0106009e, 0xFF37393B); // dark_surface_bright
        M3_COLORS.put(0x0106009f, 0xFF131314); // dark_surface_dim
        M3_COLORS.put(0x010600a0, 0xFF444746); // dark_surface_variant
        M3_COLORS.put(0x010600a1, 0xFFC4C7C5); // dark_on_surface_variant
        M3_COLORS.put(0x010600a2, 0xFF8E918F); // dark_outline
        M3_COLORS.put(0x010600a3, 0xFFF2B8B5); // dark_error
        M3_COLORS.put(0x010600a4, 0xFF601410); // dark_on_error
        M3_COLORS.put(0x010600a5, 0xFF8C1D18); // dark_error_container
        M3_COLORS.put(0x010600a6, 0xFFF9DEDC); // dark_on_error_container
        // Fixed & outline variant (0x010600b4..0x010600c1)
        M3_COLORS.put(0x010600b4, 0xFFD3E3FD); // primary_fixed
        M3_COLORS.put(0x010600b5, 0xFFA8C7FA); // primary_fixed_dim
        M3_COLORS.put(0x010600b6, 0xFF041E49); // on_primary_fixed
        M3_COLORS.put(0x010600b7, 0xFF0842A0); // on_primary_fixed_variant
        M3_COLORS.put(0x010600b8, 0xFFC2E7FF); // secondary_fixed
        M3_COLORS.put(0x010600b9, 0xFF7FCFFF); // secondary_fixed_dim
        M3_COLORS.put(0x010600ba, 0xFF001D35); // on_secondary_fixed
        M3_COLORS.put(0x010600bb, 0xFF004A77); // on_secondary_fixed_variant
        M3_COLORS.put(0x010600bc, 0xFFC4EED0); // tertiary_fixed
        M3_COLORS.put(0x010600bd, 0xFF6DD58C); // tertiary_fixed_dim
        M3_COLORS.put(0x010600be, 0xFF072711); // on_tertiary_fixed
        M3_COLORS.put(0x010600bf, 0xFF0F5223); // on_tertiary_fixed_variant
        M3_COLORS.put(0x010600c0, 0xFFC4C7C5); // light_outline_variant
        M3_COLORS.put(0x010600c1, 0xFF444746); // dark_outline_variant
    }

    private static final ThreadLocal<Boolean> sProbingColor = new ThreadLocal<>();
    private static final AtomicBoolean sApplied = new AtomicBoolean(false);

    private AntigravityAppHook() {}

    private static int lookupM3Color(int resId) {
        return M3_COLORS.get(resId, 0);
    }

    private static void fillColorValue(TypedValue tv, int id, int color) {
        tv.type = TypedValue.TYPE_INT_COLOR_ARGB8;
        tv.data = color;
        tv.resourceId = id;
        tv.string = null;
    }

    /** Follows up to 4 non-resolving TYPE_REFERENCE hops to catch 0x7f06 -> 0x0106005e..0x010600c1 before A13 aliases them. */
    private static int probeM3ColorViaImpl(Object resImpl, Method getValM, int startId) {
        int cur = startId;
        TypedValue probe = new TypedValue();
        for (int hop = 0; hop < 4 && cur != 0; hop++) {
            int c = lookupM3Color(cur);
            if (c != 0) return c;
            if ((cur >>> 24) != 0x7f) return 0;
            try {
                getValM.invoke(resImpl, cur, probe, Boolean.FALSE);
            } catch (Throwable ignored) {
                return 0;
            }
            if (probe.type == TypedValue.TYPE_REFERENCE && probe.data != cur) {
                cur = probe.data;
            } else {
                return 0;
            }
        }
        return lookupM3Color(cur);
    }

    private static int probeM3ColorViaRes(Resources res, int startId) {
        int cur = startId;
        TypedValue probe = new TypedValue();
        for (int hop = 0; hop < 4 && cur != 0; hop++) {
            int c = lookupM3Color(cur);
            if (c != 0) return c;
            if ((cur >>> 24) != 0x7f) return 0;
            try {
                res.getValue(cur, probe, false);
            } catch (Throwable ignored) {
                return 0;
            }
            if (probe.type == TypedValue.TYPE_REFERENCE && probe.data != cur) {
                cur = probe.data;
            } else {
                return 0;
            }
        }
        return lookupM3Color(cur);
    }

    static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!sApplied.compareAndSet(false, true)) return;
        ClassLoader cl = lpparam.classLoader;

        // 1. WorkManager JobScheduler.forNamespace (API 34) -> default JobScheduler
        Class<?> wmJsExt = ReflectCache.findClassOptional(cl, "imf");
        if (wmJsExt != null) {
            ReflectCache.hook(wmJsExt, "a", Context.class, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    return ((Context) param.args[0]).getSystemService(Context.JOB_SCHEDULER_SERVICE);
                }
            });
        }

        // 2. WindowInsetsCompat$TypeImpl34.toPlatformType (API 34) -> mask out bit 512 (systemOverlays)
        Class<?> typeImpl34 = ReflectCache.findClassOptional(cl, "fuc");
        if (typeImpl34 != null) {
            ReflectCache.hook(typeImpl34, "a", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.args[0] = ((Integer) param.args[0]) & ~512;
                }
            });
        }

        // 2b. WindowMetricsCalculatorCompat.computeCurrentWindowMetrics (ihx.a) -> avoid WindowMetrics.getDensity() (API 34)
        Class<?> wmCalc = ReflectCache.findClassOptional(cl, "ihx");
        Class<?> wmHolder = ReflectCache.findClassOptional(cl, "ihu");
        if (wmCalc != null && wmHolder != null) {
            try {
                final Constructor<?> ihuCtor = wmHolder.getDeclaredConstructor(Rect.class, float.class);
                ihuCtor.setAccessible(true);
                ReflectCache.hook(wmCalc, "a", Context.class, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                        Context ctx = (Context) param.args[0];
                        Context appCtx = ctx.getApplicationContext();
                        Context wmCtx = ctx.isUiContext() ? ctx : (appCtx != null ? appCtx : ctx);
                        WindowManager wm = wmCtx.getSystemService(WindowManager.class);
                        if (wm == null) wm = ctx.getSystemService(WindowManager.class);
                        Rect bounds = wm.getCurrentWindowMetrics().getBounds();
                        float density = ctx.getResources().getDisplayMetrics().density;
                        return ihuCtor.newInstance(bounds, density);
                    }
                });
            } catch (NoSuchMethodException e) {
                ReflectCache.logOnce("agy-ihx", "ihu ctor missing", e);
            }
        }

        // 2c. Compose IME EditorInfo stylus handwriting gestures (bxv.ah) & visible line bounds (bxv.ai, ffi.a)
        //     Use exact-signature ReflectCache.hook() because bxv declares an unrelated HandwritingGesture method.
        Class<?> bxvCls = ReflectCache.findClassOptional(cl, "bxv");
        if (bxvCls != null) {
            Class<?> ffsCls = ReflectCache.findClassOptional(cl, "ffs");
            if (ffsCls != null) {
                ReflectCache.hook(bxvCls, "ah",
                        EditorInfo.class, CharSequence.class, long.class, ffsCls, String[].class,
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                Throwable t = param.getThrowable();
                                if (t instanceof NoClassDefFoundError || t instanceof NoSuchMethodError) {
                                    param.setResult(null);
                                }
                            }
                        });
            }
            Class<?> fcgCls = ReflectCache.findClassOptional(cl, "fcg");
            Class<?> eewCls = ReflectCache.findClassOptional(cl, "eew");
            if (fcgCls != null && eewCls != null) {
                ReflectCache.hook(bxvCls, "ai",
                        CursorAnchorInfo.Builder.class, fcgCls, eewCls,
                        XC_MethodReplacement.returnConstant(null));
            }
        }
        Class<?> ffiCls = ReflectCache.findClassOptional(cl, "ffi");
        if (ffiCls != null) {
            ReflectCache.hook(ffiCls, "a", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getThrowable() instanceof NoSuchMethodError) {
                        param.setResult(null);
                    }
                }
            });
        }

        // 2d. Compose AccessibilityManager.isRequestFromAccessibilityTool (eul.E),
        //     AccessibilityNodeInfo.setAccessibilityDataSensitive (euj.a), & rotary fling (frk.a)
        Class<?> eulCls = ReflectCache.findClassOptional(cl, "eul");
        if (eulCls != null) {
            ReflectCache.hook(eulCls, "E", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getThrowable() instanceof NoSuchMethodError) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            });
        }
        Class<?> eujCls = ReflectCache.findClassOptional(cl, "euj");
        Class<?> fujCls = ReflectCache.findClassOptional(cl, "fuj");
        if (eujCls != null && fujCls != null) {
            try {
                final Constructor<?> fujCtor = fujCls.getDeclaredConstructor(AccessibilityNodeInfo.class);
                fujCtor.setAccessible(true);
                ReflectCache.hook(eujCls, "a", int.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (param.getThrowable() instanceof NoSuchMethodError) {
                            try {
                                param.setResult(fujCtor.newInstance(AccessibilityNodeInfo.obtain()));
                            } catch (Throwable ignored) {
                                param.setResult(null);
                            }
                        }
                    }
                });
            } catch (NoSuchMethodException e) {
                ReflectCache.logOnce("agy-fuj", "fuj ctor missing", e);
            }
        }
        Class<?> frkCls = ReflectCache.findClassOptional(cl, "frk");
        if (frkCls != null) {
            ReflectCache.hook(frkCls, "a", MotionEvent.class, int.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getThrowable() instanceof NoSuchMethodError) {
                        param.setResult(null);
                    }
                }
            });
        }

        // 2e. CustomTabsIntent$Builder.build (oj.a) -> ActivityOptions.setShareIdentityEnabled (API 34)
        Class<?> ojCls = ReflectCache.findClassOptional(cl, "oj");
        Class<?> dknCls = ReflectCache.findClassOptional(cl, "dkn");
        if (ojCls != null && dknCls != null) {
            try {
                final Field ojIntent = ReflectCache.findField(ojCls, "a");
                final Field ojOpts = ReflectCache.findField(ojCls, "d");
                final Constructor<?> dknCtor = dknCls.getDeclaredConstructor(Object.class, Object.class);
                dknCtor.setAccessible(true);
                ReflectCache.hook(ojCls, "a", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (param.getThrowable() instanceof NoSuchMethodError) {
                            try {
                                Intent intent = (Intent) ReflectCache.getObject(ojIntent, param.thisObject);
                                ActivityOptions opts = (ActivityOptions) ReflectCache.getObject(ojOpts, param.thisObject);
                                Bundle b = (opts != null) ? opts.toBundle() : null;
                                param.setResult(dknCtor.newInstance(intent, b));
                            } catch (Throwable t) {
                                ReflectCache.logOnce("agy-oj", "oj.a fallback failed", t);
                            }
                        }
                    }
                });
            } catch (NoSuchMethodException e) {
                ReflectCache.logOnce("agy-dkn", "dkn ctor missing", e);
            }
        }

        // 2f. ActivityOptions.setPendingIntentBackgroundActivityStartMode (API 34) in fnh.v & bxv.az
        Class<?> fnhCls = ReflectCache.findClassOptional(cl, "fnh");
        if (fnhCls != null) {
            ReflectCache.hook(fnhCls, "v", int.class, XC_MethodReplacement.returnConstant(null));
        }
        if (bxvCls != null) {
            ReflectCache.hook(bxvCls, "az", PendingIntent.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getThrowable() instanceof NoSuchMethodError && param.args[0] instanceof PendingIntent) {
                        try {
                            ((PendingIntent) param.args[0]).send();
                            param.setResult(null);
                        } catch (PendingIntent.CanceledException ignored) {
                            param.setResult(null);
                        }
                    }
                }
            });
        }

        // 2g. TextView.setLineHeight(int unit, float lineHeight) (API 34) in AppCompatTextHelper (hn.c) & AppCompatTextView
        Class<?> appCompatTv = ReflectCache.findClassOptional(cl, "android.support.v7.widget.AppCompatTextView");
        if (appCompatTv != null) {
            ReflectCache.hook(appCompatTv, "setLineHeight", int.class, float.class, new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    TextView tv = (TextView) param.thisObject;
                    int unit = (Integer) param.args[0];
                    float val = (Float) param.args[1];
                    int px = Math.round(TypedValue.applyDimension(unit, val, tv.getResources().getDisplayMetrics()));
                    if (px >= 0) tv.setLineHeight(px);
                    return null;
                }
            });
        }
        Class<?> hnCls = ReflectCache.findClassOptional(cl, "hn");
        if (hnCls != null) {
            ReflectCache.hook(hnCls, "c", AttributeSet.class, int.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getThrowable() instanceof NoSuchMethodError) {
                        param.setResult(null);
                    }
                }
            });
        }

        // 3. Skip Android 14+ Material 3 DynamicColors ThemeOverlays (0x7f1306d7/6d9/724/726)
        //    so Activities and OneGoogle dialogs use the APK's built-in static M3 Dark/Light palette
        //    instead of colliding with Android 13 framework-res private color IDs.
        ReflectCache.hook(Resources.Theme.class, "applyStyle", int.class, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                int id = (Integer) param.args[0];
                if (id == 0x7f1306d7 || id == 0x7f1306d9 || id == 0x7f130724 || id == 0x7f130726) {
                    param.setResult(null);
                }
            }
        });

        // 3b. Intercept direct & indirect Android 14+ Material 3 dynamic system color IDs (0x0106005e..0x010600c1)
        //     before Android 13 framework-res resolves them to unrelated private colors (e.g. #7FD0FF / #000000).
        Class<?> resImpl = ReflectCache.findClassOptional(cl, "android.content.res.ResourcesImpl");
        if (resImpl != null) {
            final Method implGetVal =
                    ReflectCache.findMethodOptional(resImpl, "getValue", int.class, TypedValue.class, boolean.class);
            ReflectCache.hook(resImpl, "loadColorStateList",
                    Resources.class, TypedValue.class, int.class, Resources.Theme.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            int id = (Integer) param.args[2];
                            int c = lookupM3Color(id);
                            if (c == 0 && param.args[1] instanceof TypedValue) {
                                c = lookupM3Color(((TypedValue) param.args[1]).resourceId);
                            }
                            if (c == 0 && implGetVal != null && (id >>> 24) == 0x7f
                                    && !Boolean.TRUE.equals(sProbingColor.get())) {
                                sProbingColor.set(Boolean.TRUE);
                                try { c = probeM3ColorViaImpl(param.thisObject, implGetVal, id); }
                                finally { sProbingColor.remove(); }
                            }
                            if (c != 0) param.setResult(ColorStateList.valueOf(c));
                        }
                    });
            ReflectCache.hook(resImpl, "getValue",
                    int.class, TypedValue.class, boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (Boolean.TRUE.equals(sProbingColor.get())) return;
                            int id = (Integer) param.args[0];
                            int c = lookupM3Color(id);
                            if (c == 0 && Boolean.TRUE.equals(param.args[2])
                                    && implGetVal != null && (id >>> 24) == 0x7f) {
                                sProbingColor.set(Boolean.TRUE);
                                try { c = probeM3ColorViaImpl(param.thisObject, implGetVal, id); }
                                finally { sProbingColor.remove(); }
                            }
                            if (c != 0 && param.args[1] instanceof TypedValue) {
                                fillColorValue((TypedValue) param.args[1], id, c);
                                param.setResult(null);
                            }
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (Boolean.TRUE.equals(sProbingColor.get())) return;
                            if (param.args[1] instanceof TypedValue) {
                                TypedValue tv = (TypedValue) param.args[1];
                                int c = lookupM3Color(tv.resourceId);
                                if (c != 0) fillColorValue(tv, tv.resourceId, c);
                            }
                        }
                    });
        }

        ReflectCache.hook(Resources.Theme.class, "resolveAttribute",
                int.class, TypedValue.class, boolean.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(sProbingColor.get())
                                || !Boolean.TRUE.equals(param.args[2])
                                || !(param.args[1] instanceof TypedValue)) return;
                        Resources.Theme theme = (Resources.Theme) param.thisObject;
                        int attrId = (Integer) param.args[0];
                        TypedValue probe = new TypedValue();
                        sProbingColor.set(Boolean.TRUE);
                        try {
                            if (theme.resolveAttribute(attrId, probe, false)
                                    && probe.type == TypedValue.TYPE_REFERENCE) {
                                int c = probeM3ColorViaRes(theme.getResources(), probe.data);
                                if (c != 0) {
                                    fillColorValue((TypedValue) param.args[1], probe.data, c);
                                    param.setResult(Boolean.TRUE);
                                }
                            }
                        } catch (Throwable ignored) {
                        } finally {
                            sProbingColor.remove();
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (Boolean.TRUE.equals(sProbingColor.get())) return;
                        if (Boolean.TRUE.equals(param.getResult()) && param.args[1] instanceof TypedValue) {
                            TypedValue tv = (TypedValue) param.args[1];
                            int c = lookupM3Color(tv.resourceId);
                            if (c != 0) fillColorValue(tv, tv.resourceId, c);
                        }
                    }
                });

        ReflectCache.hook(TypedArray.class, "getValue", int.class, TypedValue.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (Boolean.TRUE.equals(param.getResult()) && param.args[1] instanceof TypedValue) {
                    TypedValue tv = (TypedValue) param.args[1];
                    int c = lookupM3Color(tv.resourceId);
                    if (c != 0) fillColorValue(tv, tv.resourceId, c);
                }
            }
        });

        ReflectCache.hook(TypedArray.class, "getColor", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                TypedArray ta = (TypedArray) param.thisObject;
                int resId = ta.getResourceId((Integer) param.args[0], 0);
                int c = lookupM3Color(resId);
                if (c != 0) param.setResult(c);
            }
        });

        ReflectCache.hook(TypedArray.class, "getColorStateList", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                TypedArray ta = (TypedArray) param.thisObject;
                int resId = ta.getResourceId((Integer) param.args[0], 0);
                int c = lookupM3Color(resId);
                if (c != 0) param.setResult(ColorStateList.valueOf(c));
            }
        });
    }
}
