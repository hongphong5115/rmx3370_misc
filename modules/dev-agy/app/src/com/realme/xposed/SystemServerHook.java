package com.realme.xposed;

import android.content.Context;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.text.TextUtils;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.realme.config.ActionSpec;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ProcessConfigCache;
import com.realme.xposed.common.ReflectCache;
import com.realme.xposed.server.AntigravitySdkCompatHook;
import com.realme.xposed.server.ServerEnv;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Coordinates system_server hooks and ColorOS power long-press (startSpeech) override. */
public final class SystemServerHook {

    private static final ProcessConfigCache CONFIG = new ProcessConfigCache("system_server");

    private static volatile Field sPwmExtContextField, sPwmExtSpeechHandledField;
    private static volatile Field sPwmExtClearPowerDownField, sPwmExtBaseField;
    private static volatile Method sPwmExtInConfineModeMethod, sPmGoToSleepMethod;
    private static volatile Method sPwmIsUserSetupCompleteMethod, sPwmPerformHapticMethod;
    private static volatile Method sPwmShowGlobalActionsMethod, sPwmGetWrapperMethod;
    private static volatile Method sWrapperLaunchAssistMethod;

    private SystemServerHook() {}

    public static void init(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader cl = lpparam.classLoader;
        ServerEnv.init(cl);
        AntigravitySdkCompatHook.init(cl);
        SystemBarsServerHook.init(cl);
        WindowMultiTaskHook.init(cl);
        MultiAudioHook.init(cl);
        Rotation180ServerHook.init(cl);

        Class<?> pwmExtCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_PWM_EXT_IMPL);
        if (pwmExtCls == null) return;

        sPwmExtContextField = ReflectCache.findField(pwmExtCls, "mContext");
        sPwmExtSpeechHandledField = ReflectCache.findField(pwmExtCls, "mSpeechLongPressHandled");
        sPwmExtClearPowerDownField = ReflectCache.findField(pwmExtCls, "mClearPowerKeyDownRecord");
        sPwmExtBaseField = ReflectCache.findField(pwmExtCls, "mBase");
        sPwmExtInConfineModeMethod = ReflectCache.findMethod(pwmExtCls, "isInConfineMode");
        sPmGoToSleepMethod = ReflectCache.findMethodOptional(PowerManager.class, "goToSleep", long.class);

        ReflectCache.hook(pwmExtCls, "overrideSystemReady", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object ctxObj = ReflectCache.getObject(sPwmExtContextField, param.thisObject);
                if (!(ctxObj instanceof Context)) return;
                Context ctx = (Context) ctxObj;
                CONFIG.ensureStarted(ctx);
                CONFIG.addListener((oldCfg, newCfg) -> ServerEnv.post(() -> applyConfig(newCfg, false)));
                ConfigData initial = CONFIG.get();
                ServerEnv.post(() -> applyConfig(initial, true));
            }
        });

        if (ReflectCache.findMethodOptional(pwmExtCls, "isSpeechDisabled") != null) {
            ReflectCache.hook(pwmExtCls, "isSpeechDisabled", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (CONFIG.get().powerLongPressEnabled) param.setResult(Boolean.FALSE);
                }
            });
        }

        ReflectCache.hook(pwmExtCls, "startSpeech", int.class, boolean.class, long.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                handleStartSpeech(param);
            }
        });
    }

    private static void applyConfig(ConfigData cfg, boolean isSystemReady) {
        if (cfg == null) return;
        if (isSystemReady) {
            SystemBarsServerHook.onConfigUpdated(cfg);
            WindowMultiTaskHook.onConfigUpdated(cfg);
            MultiAudioHook.onSystemReady(cfg);
            Rotation180ServerHook.onSystemReady(cfg);
        } else {
            SystemBarsServerHook.onConfigUpdated(cfg);
            WindowMultiTaskHook.onConfigUpdated(cfg);
            MultiAudioHook.onConfigUpdated(cfg);
            Rotation180ServerHook.onConfigUpdated(cfg);
        }
    }

    private static void ensurePwmBaseMethods(Object pwm) {
        if (pwm == null || sPwmGetWrapperMethod != null) return;
        Class<?> cls = pwm.getClass();
        sPwmIsUserSetupCompleteMethod = ReflectCache.findMethod(cls, "isUserSetupComplete");
        sPwmPerformHapticMethod = ReflectCache.findMethodOptional(
                cls, "performHapticFeedback", int.class, String.class, int.class, boolean.class, String.class);
        sPwmShowGlobalActionsMethod = ReflectCache.findMethod(cls, "showGlobalActions");
        sPwmGetWrapperMethod = ReflectCache.findMethod(cls, "getWrapper");
    }

    private static void handleStartSpeech(XC_MethodHook.MethodHookParam param) {
        ConfigData cfg = CONFIG.get();
        if (!(Boolean) param.args[1] || !cfg.powerLongPressEnabled) return;
        Object thiz = param.thisObject;
        if (ReflectCache.getBoolean(sPwmExtSpeechHandledField, thiz, false)) {
            param.setResult(null);
            return;
        }
        Object pwm = ReflectCache.getObject(sPwmExtBaseField, thiz);
        if (pwm == null) return;
        ensurePwmBaseMethods(pwm);
        if (Boolean.TRUE.equals(ReflectCache.invoke(sPwmExtInConfineModeMethod, thiz))
                || !Boolean.TRUE.equals(ReflectCache.invoke(sPwmIsUserSetupCompleteMethod, pwm))) {
            param.setResult(null);
            return;
        }

        Object ctxObj = ReflectCache.getObject(sPwmExtContextField, thiz);
        Context ctx = (ctxObj instanceof Context) ? (Context) ctxObj : null;
        String actionSpec = cfg.powerLongPressAction;
        if (TextUtils.isEmpty(actionSpec) || ActionSpec.ACTION_NONE.equals(actionSpec)) {
            markHandled(thiz);
            param.setResult(null);
            return;
        }

        if (ctx != null && sPwmPerformHapticMethod != null) {
            ReflectCache.invoke(sPwmPerformHapticMethod, pwm,
                    Process.myUid(), ctx.getOpPackageName(), 0, Boolean.TRUE, "RealmeTweak - Power Long Press");
        }

        boolean dispatched = false;
        if (ActionSpec.ACTION_QS_POWER_MENU.equals(actionSpec) && sPwmShowGlobalActionsMethod != null) {
            ReflectCache.invoke(sPwmShowGlobalActionsMethod, pwm);
            dispatched = true;
        } else if (ActionSpec.ACTION_QS_LOCK_SCREEN.equals(actionSpec) && ctx != null && sPmGoToSleepMethod != null) {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                ReflectCache.invoke(sPmGoToSleepMethod, pm, SystemClock.uptimeMillis());
                dispatched = true;
            }
        } else {
            Object wrapper = ReflectCache.invoke(sPwmGetWrapperMethod, pwm);
            if (wrapper != null) {
                Method launch = sWrapperLaunchAssistMethod;
                if (launch == null) {
                    launch = ReflectCache.findMethod(wrapper.getClass(), "launchAssistAction",
                            String.class, int.class, long.class, int.class, int.class);
                    sWrapperLaunchAssistMethod = launch;
                }
                if (launch != null) {
                    ReflectCache.invoke(launch, wrapper,
                            ConfigStore.HINT_POWER_LONG_PRESS, (Integer) param.args[0], (Long) param.args[2], 6, 1);
                    dispatched = true;
                }
            }
        }

        if (dispatched) {
            markHandled(thiz);
            param.setResult(null);
        }
    }

    private static void markHandled(Object thiz) {
        ReflectCache.setBoolean(sPwmExtSpeechHandledField, thiz, true);
        ReflectCache.setBoolean(sPwmExtClearPowerDownField, thiz, true);
    }
}
