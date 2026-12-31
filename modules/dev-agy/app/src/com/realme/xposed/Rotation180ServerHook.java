package com.realme.xposed;

import android.view.Surface;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ActionSpec;
import com.realme.config.ConfigData;
import com.realme.config.RotationPolicy;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import com.realme.xposed.server.Rotation180Reflect;
import com.realme.xposed.server.ServerEnv;
import java.util.concurrent.atomic.AtomicBoolean;

/** Enables 180-degree rotation suggestion, per-app orientation rules, and ROTATION_180 cutout suppression. */
final class Rotation180ServerHook {

    private static final int UNSET = RotationPolicy.SCREEN_ORIENTATION_UNSET;
    private static final String EXTRA_PREV_ORIENT = "com_realme_repropose_prev_orient";

    private static volatile ConfigData sConfig = new ConfigData();
    private static final AtomicBoolean sHomeResetScheduled = new AtomicBoolean(false);
    private static final AtomicBoolean sPortraitExitResetScheduled = new AtomicBoolean(false);
    private static final ThreadLocal<Boolean> sInFixedRotationQuery = new ThreadLocal<>();

    private Rotation180ServerHook() {}

    static void init(ClassLoader cl) {
        Rotation180Reflect.init(cl);
        hookDisplayRotation(cl);
        hookActivityRecordOrientation(cl);
        hookFixedRotation(cl);
        hookForceLauncherRotate(cl);
        hookDisplayCutoutAt180(cl);
    }

    static void onSystemReady(ConfigData cfg) {
        if (cfg != null) sConfig = cfg;
    }

    static void onConfigUpdated(ConfigData cfg) {
        if (cfg == null) return;
        ConfigData prev = sConfig;
        sConfig = cfg;
        if (prev.rotationSuggestion180 != cfg.rotationSuggestion180
                || !prev.appRotationModes.equals(cfg.appRotationModes)) {
            Rotation180Reflect.syncDisplayRotationAsync(
                    prev.rotationSuggestion180 && !cfg.rotationSuggestion180, () -> sConfig);
        }
    }

    private static void hookDisplayRotation(ClassLoader cl) {
        Class<?> drCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_DISPLAY_ROTATION);
        if (drCls == null) return;

        ReflectCache.hookAllCtors(drCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Rotation180Reflect.captureDefaultDisplayRotation(param.thisObject);
            }
        });

        ReflectCache.hook(drCls, "isValidRotationChoice", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object dr = param.thisObject;
                Rotation180Reflect.captureDefaultDisplayRotation(dr);
                if (!sConfig.rotationSuggestion180
                        || !ReflectCache.getBoolean(Rotation180Reflect.sDrIsDefaultDisplayField, dr, false)) return;
                int preferred = (Integer) param.args[0];
                if (preferred != ReflectCache.getInt(Rotation180Reflect.sDrUpsideDownRotationField, dr, -1)) return;
                if (ServerEnv.isKeyguardShowing(ReflectCache.getObject(Rotation180Reflect.sDrDisplayPolicyField, dr))) return;
                int appOrient = ReflectCache.getInt(Rotation180Reflect.sDrCurrentAppOrientationField, dr, -1);
                if (RotationPolicy.isRotation180ChoiceAllowed(appOrient, preferred)) {
                    param.setResult(Boolean.TRUE);
                }
            }
        });

        ReflectCache.hook(drCls, "rotationForOrientation", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (Boolean.TRUE.equals(sInFixedRotationQuery.get())) return;
                ConfigData cfg = sConfig;
                Object res = param.getResult();
                Object dr = param.thisObject;
                if (!cfg.rotationSuggestion180 || !(res instanceof Integer) || (Integer) res != Surface.ROTATION_0) return;
                if (!ReflectCache.getBoolean(Rotation180Reflect.sDrIsDefaultDisplayField, dr, false)
                        || ReflectCache.getInt(Rotation180Reflect.sDrUserRotationModeField, dr, -1) != Rotation180Reflect.USER_ROTATION_LOCKED) return;
                int userRot = ReflectCache.getInt(Rotation180Reflect.sDrUserRotationField, dr, -1);
                if (userRot != Surface.ROTATION_90 && userRot != Surface.ROTATION_270) return;
                Object dp = ReflectCache.getObject(Rotation180Reflect.sDrDisplayPolicyField, dr);
                if (ServerEnv.isKeyguardShowing(dp)) return;
                Object dc = ReflectCache.getObject(Rotation180Reflect.sDrDisplayContentField, dr);
                String homePkg = Rotation180Reflect.resolveActiveHomePackage(dc);
                if (homePkg != null && cfg.shouldResetLandscapeOnHome(homePkg)) {
                    int targetRot = cfg.resolveHomePortraitResetRotation(homePkg, Rotation180Reflect.getProposedRotationSafe(dr));
                    if (targetRot == Surface.ROTATION_180) param.setResult(Surface.ROTATION_180);
                    Rotation180Reflect.scheduleLandscapeResetAsync(dr, dp, dc, targetRot, true, false, sHomeResetScheduled, () -> sConfig);
                }
            }
        });

        ReflectCache.hook(drCls, "updateOrientation", int.class, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!sConfig.rotationSuggestion180 || !(param.args[0] instanceof Integer)) return;
                int prevOrient = ReflectCache.getInt(Rotation180Reflect.sDrCurrentAppOrientationField, param.thisObject, -1);
                if ((Integer) param.args[0] != prevOrient
                        && !Rotation180Reflect.isProposalValidForCurrentOrientation(param.thisObject, prevOrient)) {
                    param.setObjectExtra(EXTRA_PREV_ORIENT, prevOrient);
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object prevObj = param.getObjectExtra(EXTRA_PREV_ORIENT);
                if (prevObj instanceof Integer && sConfig.rotationSuggestion180) {
                    Rotation180Reflect.reProposeIfNewlyValid(param.thisObject, (Integer) prevObj);
                }
            }
        });
    }

    private static void hookActivityRecordOrientation(ClassLoader cl) {
        Class<?> arCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_ACTIVITY_RECORD);
        if (arCls == null) return;

        ReflectCache.hook(arCls, "getOrientation", int.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.rotationSuggestion180 || !(param.getResult() instanceof Integer)) return;
                int orig = (Integer) param.getResult();
                if (orig == UNSET) return;
                Object ar = param.thisObject;
                String pkg = readPackage(ar);
                int actType = readActivityType(ar);
                if (!ActionSpec.isTrackableForegroundPackage(pkg) || actType == Rotation180Reflect.ACTIVITY_TYPE_DREAM) return;
                int target = cfg.resolveEffectiveActivityOrientation(pkg, actType == Rotation180Reflect.ACTIVITY_TYPE_HOME, orig);
                if (target == UNSET) return;
                Object dc = ReflectCache.invoke(Rotation180Reflect.sArGetDisplayContentMethod, ar);
                if (ServerEnv.isDefaultDisplay(dc) && !ServerEnv.isKeyguardShowing(ServerEnv.getDisplayPolicy(dc))) {
                    param.setResult(target);
                }
            }
        });

        ReflectCache.hook(arCls, "setRequestedOrientation", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.rotationSuggestion180 || !(param.args[0] instanceof Integer)) return;
                int requested = (Integer) param.args[0];
                Object ar = param.thisObject;
                if (!RotationPolicy.isPortraitOrientation(requested) || !Rotation180Reflect.isAlreadyDrawnForeground(ar)) return;
                String pkg = readPackage(ar);
                int actType = readActivityType(ar);
                if (!ActionSpec.isTrackableForegroundPackage(pkg)
                        || actType == Rotation180Reflect.ACTIVITY_TYPE_DREAM
                        || !cfg.shouldResetLandscapeOnPortraitRequest(pkg, actType == Rotation180Reflect.ACTIVITY_TYPE_HOME, requested)) return;
                Object dc = ReflectCache.invoke(Rotation180Reflect.sArGetDisplayContentMethod, ar);
                Object dp = ServerEnv.getDisplayPolicy(dc);
                if (!ServerEnv.isDefaultDisplay(dc) || ServerEnv.isKeyguardShowing(dp)) return;
                Object dr = Rotation180Reflect.resolveDisplayRotation(dc);
                if (dr == null || ReflectCache.getInt(Rotation180Reflect.sDrUserRotationModeField, dr, -1) != Rotation180Reflect.USER_ROTATION_LOCKED) return;
                int userRot = ReflectCache.getInt(Rotation180Reflect.sDrUserRotationField, dr, -1);
                if (userRot != Surface.ROTATION_90 && userRot != Surface.ROTATION_270) return;
                int targetRot = RotationPolicy.choosePortraitResetRotation(Rotation180Reflect.getProposedRotationSafe(dr));
                Rotation180Reflect.scheduleLandscapeResetAsync(dr, dp, dc, targetRot, false, true, sPortraitExitResetScheduled, () -> sConfig);
            }
        });
    }

    private static void hookFixedRotation(ClassLoader cl) {
        Class<?> dcCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayContent");
        Class<?> arCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_ACTIVITY_RECORD);
        if (dcCls == null || arCls == null
                || Rotation180Reflect.sArGetRequestedOrientationMethod == null
                || Rotation180Reflect.sDcGetRotationMethod == null
                || Rotation180Reflect.sDrRotationForOrientationMethod == null) return;

        ReflectCache.hook(dcCls, "rotationForActivityInDifferentOrientation", arCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.rotationSuggestion180 || !(param.getResult() instanceof Integer)) return;
                int origRot = (Integer) param.getResult();
                Object ar = param.args[0], dc = param.thisObject;
                if (origRot < 0 || ar == null || !ServerEnv.isDefaultDisplay(dc)
                        || ServerEnv.isKeyguardShowing(ServerEnv.getDisplayPolicy(dc))) return;
                String pkg = readPackage(ar);
                int actType = readActivityType(ar);
                if (!ActionSpec.isTrackableForegroundPackage(pkg) || actType == Rotation180Reflect.ACTIVITY_TYPE_DREAM) return;
                boolean isHome = (actType == Rotation180Reflect.ACTIVITY_TYPE_HOME);
                Object origOrientObj = ReflectCache.invoke(Rotation180Reflect.sArGetRequestedOrientationMethod, ar);
                if (!(origOrientObj instanceof Integer)) return;
                int targetOrient = cfg.resolveEffectiveActivityOrientation(pkg, isHome, (Integer) origOrientObj);
                Object dr = targetOrient != UNSET ? Rotation180Reflect.resolveDisplayRotation(dc) : null;
                Object curRotObj = dr != null ? ReflectCache.invoke(Rotation180Reflect.sDcGetRotationMethod, dc) : null;
                if (!(curRotObj instanceof Integer)) return;
                int currentRot = (Integer) curRotObj;
                if (RotationPolicy.shouldPreserveHomeFixedPortrait0(isHome, targetOrient, currentRot, origRot)) return;
                int newRot;
                sInFixedRotationQuery.set(Boolean.TRUE);
                try {
                    Object r = ReflectCache.invoke(Rotation180Reflect.sDrRotationForOrientationMethod, dr, targetOrient, currentRot);
                    if (!(r instanceof Integer)) return;
                    newRot = (Integer) r;
                } finally {
                    sInFixedRotationQuery.remove();
                }
                if (isHome && newRot == Surface.ROTATION_0
                        && ReflectCache.getInt(Rotation180Reflect.sDrUserRotationModeField, dr, -1) == Rotation180Reflect.USER_ROTATION_LOCKED) {
                    int userRot = ReflectCache.getInt(Rotation180Reflect.sDrUserRotationField, dr, -1);
                    if (userRot == Surface.ROTATION_90 || userRot == Surface.ROTATION_270) {
                        newRot = cfg.resolveHomePortraitResetRotation(pkg, Rotation180Reflect.getProposedRotationSafe(dr));
                    }
                }
                if (newRot == currentRot) param.setResult(-1);
                else if (newRot != origRot) param.setResult(newRot);
            }
        });
    }

    private static void hookForceLauncherRotate(ClassLoader cl) {
        Class<?> extCls = ReflectCache.findClassOptional(cl, ColorOs13Symbols.SERVER_DISPLAY_ROTATION_EXT_IMPL);
        Class<?> wcCls = ReflectCache.findClassOptional(cl, "com.android.server.wm.WindowContainer");
        if (extCls == null || wcCls == null) return;
        ReflectCache.hook(extCls, "forceLauncherRotate", int.class, wcCls, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                ConfigData cfg = sConfig;
                if (!cfg.rotationSuggestion180 || (Integer) param.args[0] != Surface.ROTATION_180
                        || param.args[1] == null || Rotation180Reflect.sWcAsActivityRecordMethod == null) return;
                Object ar = ReflectCache.invoke(Rotation180Reflect.sWcAsActivityRecordMethod, param.args[1]);
                if (ar != null && readActivityType(ar) == Rotation180Reflect.ACTIVITY_TYPE_HOME
                        && cfg.shouldAllowLauncher180(readPackage(ar))) {
                    param.setResult(Surface.ROTATION_180);
                }
            }
        });
    }

    private static void hookDisplayCutoutAt180(ClassLoader cl) {
        Class<?> dcCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayContent");
        if (dcCls == null || Rotation180Reflect.sWmNoCutout == null) return;
        ReflectCache.hook(dcCls, "calculateDisplayCutoutForRotation", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (sConfig.rotationSuggestion180
                        && param.args[0] instanceof Integer && (Integer) param.args[0] == Surface.ROTATION_180
                        && ServerEnv.isDefaultDisplay(param.thisObject)
                        && Rotation180Reflect.sWmNoCutout != null) {
                    param.setResult(Rotation180Reflect.sWmNoCutout);
                }
            }
        });
    }

    private static String readPackage(Object ar) {
        Object pkg = ReflectCache.getObject(Rotation180Reflect.sArPackageNameField, ar);
        return (pkg instanceof String) ? (String) pkg : null;
    }

    private static int readActivityType(Object ar) {
        Object t = ReflectCache.invoke(Rotation180Reflect.sArGetActivityTypeMethod, ar);
        return (t instanceof Integer) ? (Integer) t : -1;
    }
}
