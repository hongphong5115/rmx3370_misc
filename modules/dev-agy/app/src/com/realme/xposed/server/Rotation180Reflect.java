package com.realme.xposed.server;

import android.view.Surface;
import com.realme.config.ConfigData;
import com.realme.config.RotationPolicy;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** Cached reflection handles and async WMS rotation helpers for Rotation180ServerHook. */
public final class Rotation180Reflect {

    public static final int USER_ROTATION_LOCKED = 1;
    public static final int ACTIVITY_TYPE_HOME = 2;
    public static final int ACTIVITY_TYPE_DREAM = 5;

    public static volatile Object sDefaultDisplayRotation;
    public static volatile Object sWmNoCutout;

    public static volatile Field sDrIsDefaultDisplayField, sDrCurrentAppOrientationField;
    public static volatile Field sDrUpsideDownRotationField, sDrUserRotationModeField;
    public static volatile Field sDrUserRotationField, sDrRotationField, sDrOrientationListenerField;
    public static volatile Field sDrDisplayContentField, sDrDisplayPolicyField, sDrServiceField;
    public static volatile Method sDrIsRotationChoicePossibleMethod, sDrIsValidRotationChoiceMethod;
    public static volatile Method sDrSendProposedRotationMethod, sDrRotationForOrientationMethod;
    public static volatile Method sDrSetUserRotationMethod;
    private static volatile Method sOrientListenerGetProposedMethod;

    public static volatile Field sArPackageNameField, sArFirstWindowDrawnField, sArVisibleRequestedField;
    public static volatile Method sArGetDisplayContentMethod, sArGetActivityTypeMethod, sArGetRequestedOrientationMethod;

    public static volatile Field sDcDisplayRotationField;
    public static volatile Method sDcGetRotationMethod, sWcGetLastOrientationSourceMethod, sWcAsActivityRecordMethod;

    private Rotation180Reflect() {}

    public static void init(ClassLoader cl) {
        Class<?> drCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_DISPLAY_ROTATION);
        if (drCls != null) {
            sDrIsDefaultDisplayField = ReflectCache.findField(drCls, "isDefaultDisplay");
            sDrCurrentAppOrientationField = ReflectCache.findField(drCls, "mCurrentAppOrientation");
            sDrUpsideDownRotationField = ReflectCache.findField(drCls, "mUpsideDownRotation");
            sDrUserRotationModeField = ReflectCache.findField(drCls, "mUserRotationMode");
            sDrUserRotationField = ReflectCache.findField(drCls, "mUserRotation");
            sDrRotationField = ReflectCache.findFieldOptional(drCls, "mRotation");
            sDrOrientationListenerField = ReflectCache.findFieldOptional(drCls, "mOrientationListener");
            sDrDisplayContentField = ReflectCache.findField(drCls, "mDisplayContent");
            sDrDisplayPolicyField = ReflectCache.findField(drCls, "mDisplayPolicy");
            sDrServiceField = ReflectCache.findField(drCls, "mService");
            sDrIsRotationChoicePossibleMethod = ReflectCache.findMethodOptional(drCls, "isRotationChoicePossible", int.class);
            sDrIsValidRotationChoiceMethod = ReflectCache.findMethodOptional(drCls, "isValidRotationChoice", int.class);
            sDrSendProposedRotationMethod = ReflectCache.findMethodOptional(drCls, "sendProposedRotationChangeToStatusBarInternal", int.class, boolean.class);
            sDrRotationForOrientationMethod = ReflectCache.findMethodOptional(drCls, "rotationForOrientation", int.class, int.class);
            sDrSetUserRotationMethod = ReflectCache.findMethod(drCls, "setUserRotation", int.class, int.class);
        }
        Class<?> arCls = ReflectCache.findClass(cl, ColorOs13Symbols.SERVER_ACTIVITY_RECORD);
        if (arCls != null) {
            sArPackageNameField = ReflectCache.findField(arCls, "packageName");
            sArFirstWindowDrawnField = ReflectCache.findFieldOptional(arCls, "firstWindowDrawn");
            sArVisibleRequestedField = ReflectCache.findFieldOptional(arCls, "mVisibleRequested");
            sArGetDisplayContentMethod = ReflectCache.findMethod(arCls, "getDisplayContent");
            sArGetActivityTypeMethod = ReflectCache.findMethodOptional(arCls, "getActivityType");
            sArGetRequestedOrientationMethod = ReflectCache.findMethodOptional(arCls, "getRequestedOrientation");
        }
        Class<?> dcCls = ReflectCache.findClass(cl, "com.android.server.wm.DisplayContent");
        if (dcCls != null) {
            sDcDisplayRotationField = ReflectCache.findFieldOptional(dcCls, "mDisplayRotation");
            sDcGetRotationMethod = ReflectCache.findMethodOptional(dcCls, "getRotation");
        }
        Class<?> wcCls = ReflectCache.findClassOptional(cl, "com.android.server.wm.WindowContainer");
        if (wcCls != null) {
            sWcGetLastOrientationSourceMethod = ReflectCache.findMethodOptional(wcCls, "getLastOrientationSource");
            sWcAsActivityRecordMethod = ReflectCache.findMethodOptional(wcCls, "asActivityRecord");
        }
        Class<?> cutCls = ReflectCache.findClassOptional(cl, "com.android.server.wm.utils.WmDisplayCutout");
        if (cutCls != null) {
            sWmNoCutout = ReflectCache.getStaticObject(ReflectCache.findFieldOptional(cutCls, "NO_CUTOUT"));
        }
    }

    public static void captureDefaultDisplayRotation(Object dr) {
        if (dr != null && sDefaultDisplayRotation != dr && ReflectCache.getBoolean(sDrIsDefaultDisplayField, dr, false)) {
            sDefaultDisplayRotation = dr;
        }
    }

    public static Object resolveDisplayRotation(Object dc) {
        Object dr = (dc != null && sDcDisplayRotationField != null) ? ReflectCache.getObject(sDcDisplayRotationField, dc) : null;
        if (dr != null) {
            captureDefaultDisplayRotation(dr);
            return dr;
        }
        return sDefaultDisplayRotation;
    }

    public static boolean isAlreadyDrawnForeground(Object ar) {
        return ar != null
                && ReflectCache.getBoolean(sArFirstWindowDrawnField, ar, false)
                && ReflectCache.getBoolean(sArVisibleRequestedField, ar, false);
    }

    public static int getProposedRotationSafe(Object dr) {
        Object listener = (dr != null && sDrOrientationListenerField != null)
                ? ReflectCache.getObject(sDrOrientationListenerField, dr) : null;
        if (listener == null) return -1;
        Method m = sOrientListenerGetProposedMethod;
        if (m == null) {
            m = ReflectCache.findMethodOptional(listener.getClass(), "getProposedRotation");
            sOrientListenerGetProposedMethod = m;
        }
        Object res = ReflectCache.invoke(m, listener);
        return (res instanceof Integer) ? (Integer) res : -1;
    }

    public static boolean isProposalValidForCurrentOrientation(Object dr, int appOrient) {
        if (dr == null || sDrRotationField == null || sDrIsRotationChoicePossibleMethod == null
                || sDrIsValidRotationChoiceMethod == null
                || !ReflectCache.getBoolean(sDrIsDefaultDisplayField, dr, false)
                || ReflectCache.getInt(sDrUserRotationModeField, dr, -1) != USER_ROTATION_LOCKED
                || ServerEnv.isKeyguardShowing(ReflectCache.getObject(sDrDisplayPolicyField, dr))) {
            return false;
        }
        int proposed = getProposedRotationSafe(dr);
        if (proposed < 0 || proposed == ReflectCache.getInt(sDrRotationField, dr, -1)) return false;
        return Boolean.TRUE.equals(ReflectCache.invoke(sDrIsRotationChoicePossibleMethod, dr, appOrient))
                && Boolean.TRUE.equals(ReflectCache.invoke(sDrIsValidRotationChoiceMethod, dr, proposed));
    }

    public static void reProposeIfNewlyValid(Object dr, int prevAppOrient) {
        if (dr == null || sDrSendProposedRotationMethod == null) return;
        int newOrient = ReflectCache.getInt(sDrCurrentAppOrientationField, dr, -1);
        if (!RotationPolicy.shouldReproposeAfterOrientationUpdate(
                prevAppOrient, newOrient, false, isProposalValidForCurrentOrientation(dr, newOrient))) {
            return;
        }
        int proposed = getProposedRotationSafe(dr);
        if (proposed >= 0) ReflectCache.invoke(sDrSendProposedRotationMethod, dr, proposed, Boolean.TRUE);
    }

    public static String resolveActiveHomePackage(Object dc) {
        if (dc == null || sWcGetLastOrientationSourceMethod == null || sWcAsActivityRecordMethod == null) return null;
        Object cur = dc;
        for (int depth = 0; depth < 8 && cur != null; depth++) {
            Object ar = ReflectCache.invoke(sWcAsActivityRecordMethod, cur);
            if (ar != null) {
                Object typeObj = ReflectCache.invoke(sArGetActivityTypeMethod, ar);
                if (typeObj instanceof Integer && (Integer) typeObj == ACTIVITY_TYPE_HOME) {
                    Object pkg = ReflectCache.getObject(sArPackageNameField, ar);
                    return (pkg instanceof String) ? (String) pkg : null;
                }
                return null;
            }
            Object next = ReflectCache.invoke(sWcGetLastOrientationSourceMethod, cur);
            if (next == cur) return null;
            cur = next;
        }
        return null;
    }

    public static void scheduleLandscapeResetAsync(
            Object dr, Object dp, Object dc, int targetPortraitRot,
            boolean requireHomeStillActive, boolean forceTraversal,
            AtomicBoolean scheduledFlag, Supplier<ConfigData> configSupplier) {
        if (dr == null || dp == null || dc == null || !scheduledFlag.compareAndSet(false, true)) return;
        if (!ServerEnv.postOnDisplayHandler(dp, () -> {
            scheduledFlag.set(false);
            ConfigData cfg = configSupplier.get();
            if (cfg == null || !cfg.rotationSuggestion180) return;
            Object wms = ReflectCache.getObject(sDrServiceField, dr);
            boolean[] shouldReset = {false};
            if (!ServerEnv.withGlobalLock(wms, () -> {
                if (ServerEnv.isKeyguardShowing(dp)
                        || ReflectCache.getInt(sDrUserRotationModeField, dr, -1) != USER_ROTATION_LOCKED) return;
                int userRot = ReflectCache.getInt(sDrUserRotationField, dr, -1);
                if (userRot != Surface.ROTATION_90 && userRot != Surface.ROTATION_270) return;
                if (requireHomeStillActive) {
                    String homePkg = resolveActiveHomePackage(dc);
                    if (homePkg == null || !cfg.shouldResetLandscapeOnHome(homePkg)) return;
                }
                shouldReset[0] = true;
            }) || !shouldReset[0]) {
                return;
            }
            ServerEnv.withClearedIdentity(() ->
                    ReflectCache.invoke(sDrSetUserRotationMethod, dr, USER_ROTATION_LOCKED, targetPortraitRot));
            if (forceTraversal) {
                ServerEnv.withGlobalLock(wms, () -> {
                    ServerEnv.updateOrientation(dc);
                    ServerEnv.requestTraversal(wms);
                });
            }
        })) {
            scheduledFlag.set(false);
        }
    }

    public static void syncDisplayRotationAsync(boolean resetUpsideDownIfDisabled, Supplier<ConfigData> configSupplier) {
        Object dr = sDefaultDisplayRotation;
        if (dr == null) return;
        Object dp = ReflectCache.getObject(sDrDisplayPolicyField, dr);
        Object dc = ReflectCache.getObject(sDrDisplayContentField, dr);
        Object wms = ReflectCache.getObject(sDrServiceField, dr);
        if (dp == null || dc == null || wms == null) return;
        ServerEnv.postOnDisplayHandler(dp, () -> {
            ConfigData cfg = configSupplier.get();
            if (resetUpsideDownIfDisabled && (cfg == null || !cfg.rotationSuggestion180)) {
                boolean[] needReset = {false};
                ServerEnv.withGlobalLock(wms, () -> needReset[0] =
                        ReflectCache.getInt(sDrUserRotationModeField, dr, -1) == USER_ROTATION_LOCKED
                                && ReflectCache.getInt(sDrUserRotationField, dr, -1)
                                == ReflectCache.getInt(sDrUpsideDownRotationField, dr, -1));
                if (needReset[0]) {
                    ServerEnv.withClearedIdentity(() ->
                            ReflectCache.invoke(sDrSetUserRotationMethod, dr, USER_ROTATION_LOCKED, Surface.ROTATION_0));
                }
            }
            ServerEnv.withGlobalLock(wms, () -> {
                ServerEnv.updateOrientation(dc);
                ServerEnv.requestTraversal(wms);
            });
        });
    }
}
