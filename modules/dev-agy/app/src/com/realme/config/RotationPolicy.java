package com.realme.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pure-Java policy for 4-way / 180-degree rotation and per-app orientation overrides. */
public final class RotationPolicy {

    public static final int MAX_ROTATION_RULES = BarPolicy.MAX_APP_BAR_RULES;

    public static final int ROTATION_MODE_DEFAULT = 0;
    public static final int ROTATION_MODE_FORCE = 1;
    public static final int ROTATION_MODE_KEEP = 2;
    public static final int ROTATION_MODE_PORTRAIT = 3;
    public static final int ROTATION_MODE_LANDSCAPE = 4;

    public static final int SCREEN_ORIENTATION_UNSET = -2;
    public static final int SCREEN_ORIENTATION_LANDSCAPE = 0;
    public static final int SCREEN_ORIENTATION_PORTRAIT = 1;
    public static final int SCREEN_ORIENTATION_USER = 2;
    public static final int SCREEN_ORIENTATION_SENSOR_LANDSCAPE = 6;
    public static final int SCREEN_ORIENTATION_SENSOR_PORTRAIT = 7;
    public static final int SCREEN_ORIENTATION_REVERSE_LANDSCAPE = 8;
    public static final int SCREEN_ORIENTATION_REVERSE_PORTRAIT = 9;
    public static final int SCREEN_ORIENTATION_USER_LANDSCAPE = 11;
    public static final int SCREEN_ORIENTATION_USER_PORTRAIT = 12;
    public static final int SCREEN_ORIENTATION_FULL_USER = 13;

    private RotationPolicy() {}

    public static int sanitizeRotationMode(int mode) {
        return (mode >= ROTATION_MODE_FORCE && mode <= ROTATION_MODE_LANDSCAPE)
                ? mode : ROTATION_MODE_DEFAULT;
    }

    public static boolean isForcedRotationMode(int mode) {
        return mode == ROTATION_MODE_FORCE
                || mode == ROTATION_MODE_PORTRAIT
                || mode == ROTATION_MODE_LANDSCAPE;
    }

    /** Cycles per-app force button: Portrait (0/180) -> Landscape (90/270) -> Both (4-way). */
    public static int nextCycledForceRotationMode(int currentEffectiveMode) {
        if (currentEffectiveMode == ROTATION_MODE_PORTRAIT) return ROTATION_MODE_LANDSCAPE;
        if (currentEffectiveMode == ROTATION_MODE_LANDSCAPE) return ROTATION_MODE_FORCE;
        return ROTATION_MODE_PORTRAIT;
    }

    public static int defaultRotationModeFor(boolean isHomeLauncher) {
        return isHomeLauncher ? ROTATION_MODE_PORTRAIT : ROTATION_MODE_FORCE;
    }

    public static int collapseToStoredRotationMode(int targetEffectiveMode, boolean isHomeLauncher) {
        int s = sanitizeRotationMode(targetEffectiveMode);
        return (s == ROTATION_MODE_DEFAULT || s == defaultRotationModeFor(isHomeLauncher))
                ? ROTATION_MODE_DEFAULT : s;
    }

    public static int getAppRotationMode(Map<String, Integer> modes, String pkg) {
        if (pkg == null || pkg.isEmpty() || modes == null) return ROTATION_MODE_DEFAULT;
        Integer v = modes.get(pkg);
        return v != null ? sanitizeRotationMode(v) : ROTATION_MODE_DEFAULT;
    }

    public static Map<String, Integer> normalizeModes(Map<String, Integer> modes) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (modes == null) return out;
        for (Map.Entry<String, Integer> e : modes.entrySet()) {
            if (out.size() >= MAX_ROTATION_RULES) break;
            if (!ActionSpec.isValidPackageName(e.getKey()) || e.getValue() == null) continue;
            int s = sanitizeRotationMode(e.getValue());
            if (s != ROTATION_MODE_DEFAULT) out.put(e.getKey(), s);
        }
        return out;
    }

    public static int resolveEffectiveRotationMode(
            boolean masterEnabled, Map<String, Integer> modes, String pkg, boolean isHomeLauncher) {
        if (!masterEnabled) return ROTATION_MODE_KEEP;
        int mode = getAppRotationMode(modes, pkg);
        return mode != ROTATION_MODE_DEFAULT ? mode : defaultRotationModeFor(isHomeLauncher);
    }

    public static int resolveForcedAppOrientation(
            boolean masterEnabled, Map<String, Integer> modes, String pkg, boolean isHomeLauncher) {
        if (!masterEnabled || !ActionSpec.isTrackableForegroundPackage(pkg)) {
            return SCREEN_ORIENTATION_UNSET;
        }
        switch (resolveEffectiveRotationMode(masterEnabled, modes, pkg, isHomeLauncher)) {
            case ROTATION_MODE_FORCE: return SCREEN_ORIENTATION_USER;
            case ROTATION_MODE_PORTRAIT: return SCREEN_ORIENTATION_USER_PORTRAIT;
            case ROTATION_MODE_LANDSCAPE: return SCREEN_ORIENTATION_USER_LANDSCAPE;
            default: return SCREEN_ORIENTATION_UNSET;
        }
    }

    public static boolean isLandscapeOrientation(int o) {
        return o == SCREEN_ORIENTATION_LANDSCAPE || o == SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                || o == SCREEN_ORIENTATION_REVERSE_LANDSCAPE || o == SCREEN_ORIENTATION_USER_LANDSCAPE;
    }

    public static boolean isPortraitOrientation(int o) {
        return o == SCREEN_ORIENTATION_PORTRAIT || o == SCREEN_ORIENTATION_SENSOR_PORTRAIT
                || o == SCREEN_ORIENTATION_REVERSE_PORTRAIT || o == SCREEN_ORIENTATION_USER_PORTRAIT;
    }

    public static int resolveEffectiveActivityOrientation(
            boolean masterEnabled, Map<String, Integer> modes,
            String pkg, boolean isHomeLauncher, int origOrientation) {
        if (origOrientation == SCREEN_ORIENTATION_UNSET) return SCREEN_ORIENTATION_UNSET;
        if (isHomeLauncher && origOrientation == SCREEN_ORIENTATION_PORTRAIT && "com.android.launcher".equals(pkg)) {
            return SCREEN_ORIENTATION_UNSET;
        }
        int target = resolveForcedAppOrientation(masterEnabled, modes, pkg, isHomeLauncher);
        if (target == SCREEN_ORIENTATION_UNSET || origOrientation == target) {
            return SCREEN_ORIENTATION_UNSET;
        }
        if (target == SCREEN_ORIENTATION_USER
                && (origOrientation == SCREEN_ORIENTATION_FULL_USER || isLandscapeOrientation(origOrientation))) {
            return SCREEN_ORIENTATION_UNSET;
        }
        return target;
    }

    public static boolean shouldResetLandscapeOnPortraitRequest(
            boolean masterEnabled, Map<String, Integer> modes,
            String pkg, boolean isHomeLauncher, int requestedOrientation) {
        return !isHomeLauncher
                && isPortraitOrientation(requestedOrientation)
                && resolveForcedAppOrientation(masterEnabled, modes, pkg, false) == SCREEN_ORIENTATION_USER;
    }

    public static int choosePortraitResetRotation(int proposedRotation) {
        return proposedRotation == 2 ? 2 : 0;
    }

    public static boolean shouldAllowLauncher180(
            boolean masterEnabled, Map<String, Integer> modes, String pkg) {
        int target = resolveForcedAppOrientation(masterEnabled, modes, pkg, true);
        return target == SCREEN_ORIENTATION_USER || target == SCREEN_ORIENTATION_USER_PORTRAIT;
    }

    public static int resolveHomePortraitResetRotation(
            boolean masterEnabled, Map<String, Integer> modes, String homePkg, int proposedRotation) {
        return (proposedRotation == 2 && shouldAllowLauncher180(masterEnabled, modes, homePkg)) ? 2 : 0;
    }

    public static boolean shouldResetLandscapeOnHome(
            boolean masterEnabled, Map<String, Integer> modes, String homePkg) {
        if (!masterEnabled || !ActionSpec.isTrackableForegroundPackage(homePkg)) return false;
        int eff = resolveEffectiveRotationMode(masterEnabled, modes, homePkg, true);
        return eff == ROTATION_MODE_PORTRAIT || eff == ROTATION_MODE_KEEP;
    }

    public static boolean isRotation180ChoiceAllowed(int appOrientation, int preferredRotation) {
        if (preferredRotation != 2) return false;
        return appOrientation == -1 || appOrientation == 2 || appOrientation == 3
                || appOrientation == 12 || appOrientation == 13;
    }

    /** Re-propose pending sensor rotation only when orientation changed from invalid to valid. */
    public static boolean shouldReproposeAfterOrientationUpdate(
            int prevAppOrient, int newAppOrient, boolean wasChoiceValid, boolean isChoiceValidNow) {
        return prevAppOrient != newAppOrient && !wasChoiceValid && isChoiceValidNow;
    }

    public static boolean isLandscapeRotation(int surfaceRotation) {
        return surfaceRotation == 1 || surfaceRotation == 3;
    }

    /**
     * OplusLauncher QuickStep/RapidReaction hardcodes ROTATION_0 when fixed-rotated from a
     * landscape app; keep stock ROTATION_0 during landscape->Home FixedRotationTransform.
     */
    public static boolean shouldPreserveHomeFixedPortrait0(
            boolean isHomeLauncher, int targetOrientation, int currentDisplayRotation, int origFixedRotation) {
        return isHomeLauncher
                && targetOrientation == SCREEN_ORIENTATION_USER_PORTRAIT
                && origFixedRotation == 0
                && isLandscapeRotation(currentDisplayRotation);
    }

    /**
     * Resolves target activity rotation for QuickStep's SimpleOrientationTouchTransformer.
     * Stock OplusLauncher hardcodes targetRotation=0 on phones via RecentsOrientedState, which
     * rotates touches by 180 degrees during ROTATION_180 app-exit animations (turning an upward
     * App Drawer swipe into a downward Notification Shade pull).
     */
    public static int resolveInputConsumerTargetRotation(
            int requestedTargetRot, int launcherDisplayRot, int currentDisplayRot) {
        if (requestedTargetRot == 0 && launcherDisplayRot == 2 && currentDisplayRot == 2) {
            return 2;
        }
        return requestedTargetRot;
    }
}
