package com.realme.config;

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** Pure-Java configuration schema and JSON codec (zero Android/Xposed imports). */
public final class ConfigData {

    public static final int MAX_JSON_LENGTH = 65536;
    public static final int MAX_APP_BAR_RULES = BarPolicy.MAX_APP_BAR_RULES;

    public boolean cornerLeftEnabled = false;
    public String cornerLeftAction = ActionSpec.ACTION_GEMINI_FLOAT;
    public boolean cornerRightEnabled = false;
    public String cornerRightAction = ActionSpec.ACTION_CIRCLE_TO_SEARCH;
    public boolean powerLongPressEnabled = false;
    public String powerLongPressAction = ActionSpec.ACTION_QS_FLASHLIGHT;
    public boolean qsSearchEnabled = false;
    public String qsSearchAction = ActionSpec.ACTION_QS_POWER_MENU;
    public boolean dockSearchLongPressEnabled = false;
    public String dockSearchLongPressAction = ActionSpec.ACTION_CIRCLE_TO_SEARCH;

    public boolean multiAppAudioEnabled = false;
    public boolean gtLongPressBatterySaver = false;
    public boolean unlimitedFloatingWindows = false;
    public boolean forceAllAppsMultiWindow = false;

    public boolean hideStatusBar = false;
    public boolean hideNavBar = false;
    public Map<String, Integer> appBarModes = new LinkedHashMap<>();

    public boolean redFirstClockDigit = false;
    public boolean otaCardBgEnabled = false;
    public boolean otaCardHideText = false;
    public long otaCardBgVersion = 0L;
    public boolean collapsePageIndicatorGap = false;
    public boolean collapseTopStatusGap = false;
    public int dockSearchWidthPx = -1;
    public int dockSearchBottomMarginPx = -1;
    public int dockSearchScalePercent = 100;
    public boolean rotationSuggestion180 = false;
    public Map<String, Integer> appRotationModes = new LinkedHashMap<>();

    private boolean mFrozen = false;
    private boolean mFrozenPerAppStatusHide = false;
    private boolean mFrozenPerAppNavHide = false;

    public ConfigData copy() {
        ConfigData c = new ConfigData();
        c.cornerLeftEnabled = cornerLeftEnabled;
        c.cornerLeftAction = cornerLeftAction;
        c.cornerRightEnabled = cornerRightEnabled;
        c.cornerRightAction = cornerRightAction;
        c.powerLongPressEnabled = powerLongPressEnabled;
        c.powerLongPressAction = powerLongPressAction;
        c.qsSearchEnabled = qsSearchEnabled;
        c.qsSearchAction = qsSearchAction;
        c.dockSearchLongPressEnabled = dockSearchLongPressEnabled;
        c.dockSearchLongPressAction = dockSearchLongPressAction;
        c.multiAppAudioEnabled = multiAppAudioEnabled;
        c.gtLongPressBatterySaver = gtLongPressBatterySaver;
        c.unlimitedFloatingWindows = unlimitedFloatingWindows;
        c.forceAllAppsMultiWindow = forceAllAppsMultiWindow;
        c.hideStatusBar = hideStatusBar;
        c.hideNavBar = hideNavBar;
        c.appBarModes = appBarModes != null ? new LinkedHashMap<>(appBarModes) : new LinkedHashMap<>();
        c.redFirstClockDigit = redFirstClockDigit;
        c.otaCardBgEnabled = otaCardBgEnabled;
        c.otaCardHideText = otaCardHideText;
        c.otaCardBgVersion = otaCardBgVersion;
        c.collapsePageIndicatorGap = collapsePageIndicatorGap;
        c.collapseTopStatusGap = collapseTopStatusGap;
        c.dockSearchWidthPx = dockSearchWidthPx;
        c.dockSearchBottomMarginPx = dockSearchBottomMarginPx;
        c.dockSearchScalePercent = dockSearchScalePercent;
        c.rotationSuggestion180 = rotationSuggestion180;
        c.appRotationModes = appRotationModes != null ? new LinkedHashMap<>(appRotationModes) : new LinkedHashMap<>();
        return c;
    }

    private void unfreezeMaps() {
        if (!mFrozen) return;
        appBarModes = appBarModes != null ? new LinkedHashMap<>(appBarModes) : new LinkedHashMap<>();
        appRotationModes = appRotationModes != null ? new LinkedHashMap<>(appRotationModes) : new LinkedHashMap<>();
        mFrozen = false;
        mFrozenPerAppStatusHide = false;
        mFrozenPerAppNavHide = false;
    }

    public boolean isAnyCornerEnabled() { return cornerLeftEnabled || cornerRightEnabled; }
    public static int clampDockSearchScale(int pct) { return Math.max(70, Math.min(140, pct)); }

    public void setAppBarModes(Map<String, Integer> modes) {
        unfreezeMaps();
        appBarModes = BarPolicy.normalizeModes(modes);
    }

    public Map<String, Integer> getEffectiveAppBarModes() { return BarPolicy.normalizeModes(appBarModes); }
    public int getCustomizedAppCount() { return getEffectiveAppBarModes().size(); }
    public boolean hasAnyStatusHideRule() { return hideStatusBar || (mFrozen ? mFrozenPerAppStatusHide : BarPolicy.hasPerAppStatusHide(appBarModes)); }
    public boolean hasAnyNavHideRule() { return hideNavBar || (mFrozen ? mFrozenPerAppNavHide : BarPolicy.hasPerAppNavHide(appBarModes)); }
    public boolean hasAnyBarHideRule() { return hasAnyStatusHideRule() || hasAnyNavHideRule(); }
    public boolean shouldHideStatusBar(String pkg) { return BarPolicy.shouldHideStatusBar(hideStatusBar, appBarModes, pkg); }
    public boolean shouldHideNavBar(String pkg) { return BarPolicy.shouldHideNavBar(hideNavBar, appBarModes, pkg); }

    public void setAppRotationModes(Map<String, Integer> modes) {
        unfreezeMaps();
        appRotationModes = RotationPolicy.normalizeModes(modes);
    }

    public Map<String, Integer> getEffectiveAppRotationModes() { return RotationPolicy.normalizeModes(appRotationModes); }
    public int getRotationCustomizedAppCount() { return getEffectiveAppRotationModes().size(); }

    public int resolveEffectiveActivityOrientation(String pkg, boolean isHome, int origOrient) {
        return RotationPolicy.resolveEffectiveActivityOrientation(rotationSuggestion180, appRotationModes, pkg, isHome, origOrient);
    }

    public boolean shouldResetLandscapeOnPortraitRequest(String pkg, boolean isHome, int reqOrient) {
        return RotationPolicy.shouldResetLandscapeOnPortraitRequest(rotationSuggestion180, appRotationModes, pkg, isHome, reqOrient);
    }

    public int resolveHomePortraitResetRotation(String homePkg, int proposedRot) {
        return RotationPolicy.resolveHomePortraitResetRotation(rotationSuggestion180, appRotationModes, homePkg, proposedRot);
    }

    public boolean shouldAllowLauncher180(String pkg) {
        return RotationPolicy.shouldAllowLauncher180(rotationSuggestion180, appRotationModes, pkg);
    }

    public boolean shouldResetLandscapeOnHome(String homePkg) {
        return RotationPolicy.shouldResetLandscapeOnHome(rotationSuggestion180, appRotationModes, homePkg);
    }

    public static boolean isForceMultiWindowEligibleTarget(String target) {
        if (target == null) return false;
        String trimmed = target.trim();
        if (trimmed.isEmpty()) return false;
        int slash = trimmed.indexOf('/');
        String pkg = slash >= 0 ? trimmed.substring(0, slash) : trimmed;
        return !pkg.isEmpty() && !"com.android.systemui".equals(pkg) && !"com.android.launcher".equals(pkg);
    }

    public String toJsonString() {
        try {
            JSONObject o = new JSONObject();
            o.put("cornerLeftEnabled", cornerLeftEnabled);
            o.put("cornerLeftAction", ActionSpec.sanitize(cornerLeftAction, ActionSpec.ACTION_GEMINI_FLOAT));
            o.put("cornerRightEnabled", cornerRightEnabled);
            o.put("cornerRightAction", ActionSpec.sanitize(cornerRightAction, ActionSpec.ACTION_CIRCLE_TO_SEARCH));
            o.put("powerLongPressEnabled", powerLongPressEnabled);
            o.put("powerLongPressAction", ActionSpec.sanitize(powerLongPressAction, ActionSpec.ACTION_QS_FLASHLIGHT));
            o.put("qsSearchEnabled", qsSearchEnabled);
            o.put("qsSearchAction", ActionSpec.sanitize(qsSearchAction, ActionSpec.ACTION_QS_POWER_MENU));
            o.put("dockSearchLongPressEnabled", dockSearchLongPressEnabled);
            o.put("dockSearchLongPressAction", ActionSpec.sanitize(dockSearchLongPressAction, ActionSpec.ACTION_CIRCLE_TO_SEARCH));
            o.put("multiAppAudioEnabled", multiAppAudioEnabled);
            o.put("gtLongPressBatterySaver", gtLongPressBatterySaver);
            o.put("unlimitedFloatingWindows", unlimitedFloatingWindows);
            o.put("forceAllAppsMultiWindow", forceAllAppsMultiWindow);
            o.put("hideStatusBar", hideStatusBar);
            o.put("hideNavBar", hideNavBar);

            JSONObject modesObj = new JSONObject();
            for (Map.Entry<String, Integer> e : getEffectiveAppBarModes().entrySet()) {
                int s = BarPolicy.unpackStatusBarMode(e.getValue());
                int n = BarPolicy.unpackNavBarMode(e.getValue());
                JSONObject item = new JSONObject();
                if (s != BarPolicy.BAR_MODE_DEFAULT) item.put("s", s);
                if (n != BarPolicy.BAR_MODE_DEFAULT) item.put("n", n);
                modesObj.put(e.getKey(), item);
            }
            o.put("appBarModes", modesObj);
            o.put("redFirstClockDigit", redFirstClockDigit);
            o.put("otaCardBgEnabled", otaCardBgEnabled);
            o.put("otaCardHideText", otaCardHideText);
            o.put("otaCardBgVersion", Math.max(0L, otaCardBgVersion));
            o.put("collapsePageIndicatorGap", collapsePageIndicatorGap);
            o.put("collapseTopStatusGap", collapseTopStatusGap);
            o.put("dockSearchWidthPx", dockSearchWidthPx <= 0 ? -1 : Math.max(400, Math.min(1600, dockSearchWidthPx)));
            o.put("dockSearchBottomMarginPx", dockSearchBottomMarginPx < 0 ? -1 : Math.min(600, dockSearchBottomMarginPx));
            o.put("dockSearchScalePercent", clampDockSearchScale(dockSearchScalePercent));
            o.put("rotationSuggestion180", rotationSuggestion180);

            JSONObject rotObj = new JSONObject();
            for (Map.Entry<String, Integer> e : getEffectiveAppRotationModes().entrySet()) {
                rotObj.put(e.getKey(), e.getValue().intValue());
            }
            o.put("appRotationModes", rotObj);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException("Failed to serialize ConfigData", e);
        }
    }

    public static ConfigData parseValidatedJson(String raw) {
        if (raw == null || raw.isEmpty() || raw.length() > MAX_JSON_LENGTH) return null;
        try {
            JSONObject o = new JSONObject(raw);
            ConfigData c = new ConfigData();
            c.cornerLeftEnabled = o.optBoolean("cornerLeftEnabled", false);
            c.cornerLeftAction = ActionSpec.sanitize(o.optString("cornerLeftAction", ActionSpec.ACTION_GEMINI_FLOAT), ActionSpec.ACTION_GEMINI_FLOAT);
            c.cornerRightEnabled = o.optBoolean("cornerRightEnabled", false);
            c.cornerRightAction = ActionSpec.sanitize(o.optString("cornerRightAction", ActionSpec.ACTION_CIRCLE_TO_SEARCH), ActionSpec.ACTION_CIRCLE_TO_SEARCH);
            c.powerLongPressEnabled = o.optBoolean("powerLongPressEnabled", false);
            c.powerLongPressAction = ActionSpec.sanitize(o.optString("powerLongPressAction", ActionSpec.ACTION_QS_FLASHLIGHT), ActionSpec.ACTION_QS_FLASHLIGHT);
            c.qsSearchEnabled = o.optBoolean("qsSearchEnabled", false);
            c.qsSearchAction = ActionSpec.sanitize(o.optString("qsSearchAction", ActionSpec.ACTION_QS_POWER_MENU), ActionSpec.ACTION_QS_POWER_MENU);
            c.dockSearchLongPressEnabled = o.optBoolean("dockSearchLongPressEnabled", false);
            c.dockSearchLongPressAction = ActionSpec.sanitize(o.optString("dockSearchLongPressAction", ActionSpec.ACTION_CIRCLE_TO_SEARCH), ActionSpec.ACTION_CIRCLE_TO_SEARCH);
            c.multiAppAudioEnabled = o.optBoolean("multiAppAudioEnabled", false);
            c.gtLongPressBatterySaver = o.optBoolean("gtLongPressBatterySaver", false);
            c.unlimitedFloatingWindows = o.optBoolean("unlimitedFloatingWindows", false);
            c.forceAllAppsMultiWindow = o.optBoolean("forceAllAppsMultiWindow", false);
            c.hideStatusBar = o.optBoolean("hideStatusBar", false);
            c.hideNavBar = o.optBoolean("hideNavBar", false);

            Map<String, Integer> modes = parseAppBarModes(o.optJSONObject("appBarModes"));
            c.appBarModes = Collections.unmodifiableMap(modes);
            c.mFrozen = true;
            c.mFrozenPerAppStatusHide = BarPolicy.hasPerAppStatusHide(modes);
            c.mFrozenPerAppNavHide = BarPolicy.hasPerAppNavHide(modes);

            c.redFirstClockDigit = o.optBoolean("redFirstClockDigit", false);
            c.otaCardBgEnabled = o.optBoolean("otaCardBgEnabled", false);
            c.otaCardHideText = o.optBoolean("otaCardHideText", false);
            c.otaCardBgVersion = Math.max(0L, o.optLong("otaCardBgVersion", 0L));
            c.collapsePageIndicatorGap = o.optBoolean("collapsePageIndicatorGap", false);
            c.collapseTopStatusGap = o.optBoolean("collapseTopStatusGap", false);
            int rawW = o.optInt("dockSearchWidthPx", -1);
            c.dockSearchWidthPx = rawW <= 0 ? -1 : Math.max(400, Math.min(1600, rawW));
            int rawB = o.optInt("dockSearchBottomMarginPx", -1);
            c.dockSearchBottomMarginPx = rawB < 0 ? -1 : Math.min(600, rawB);
            c.dockSearchScalePercent = clampDockSearchScale(o.optInt("dockSearchScalePercent", 100));
            c.rotationSuggestion180 = o.optBoolean("rotationSuggestion180", false);
            c.appRotationModes = Collections.unmodifiableMap(parseAppRotationModes(o.optJSONObject("appRotationModes")));
            return c;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Map<String, Integer> parseAppBarModes(JSONObject obj) {
        Map<String, Integer> modes = new LinkedHashMap<>();
        if (obj == null) return modes;
        Iterator<String> it = obj.keys();
        while (it.hasNext() && modes.size() < MAX_APP_BAR_RULES) {
            String pkg = it.next();
            if (!ActionSpec.isValidPackageName(pkg)) continue;
            Object val = obj.opt(pkg);
            int s = BarPolicy.BAR_MODE_DEFAULT, n = BarPolicy.BAR_MODE_DEFAULT;
            if (val instanceof JSONObject) {
                JSONObject item = (JSONObject) val;
                s = item.optInt("s", BarPolicy.BAR_MODE_DEFAULT);
                n = item.optInt("n", BarPolicy.BAR_MODE_DEFAULT);
            } else if (val instanceof Number) {
                int raw = ((Number) val).intValue();
                s = BarPolicy.unpackStatusBarMode(raw);
                n = BarPolicy.unpackNavBarMode(raw);
            }
            int packed = BarPolicy.packBarModes(s, n);
            if (packed != BarPolicy.BAR_PACKED_DEFAULT) modes.put(pkg, packed);
        }
        return modes;
    }

    private static Map<String, Integer> parseAppRotationModes(JSONObject obj) {
        Map<String, Integer> modes = new LinkedHashMap<>();
        if (obj == null) return modes;
        Iterator<String> it = obj.keys();
        while (it.hasNext() && modes.size() < MAX_APP_BAR_RULES) {
            String pkg = it.next();
            if (!ActionSpec.isValidPackageName(pkg)) continue;
            int m = RotationPolicy.sanitizeRotationMode(obj.optInt(pkg, RotationPolicy.ROTATION_MODE_DEFAULT));
            if (m != RotationPolicy.ROTATION_MODE_DEFAULT) modes.put(pkg, m);
        }
        return modes;
    }
}
