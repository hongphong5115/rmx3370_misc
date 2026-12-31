package com.realme.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pure-Java policy for per-app status/navigation bar visibility overrides and bit-packing. */
public final class BarPolicy {

    public static final int MAX_APP_BAR_RULES = 512;

    public static final int BAR_MODE_DEFAULT = 0;
    public static final int BAR_MODE_SHOW = 1;
    public static final int BAR_MODE_HIDE = 2;

    public static final int BAR_PACKED_DEFAULT = 0;
    public static final int BAR_PACKED_SHOW_BOTH = BAR_MODE_SHOW | (BAR_MODE_SHOW << 2);
    public static final int BAR_PACKED_HIDE_BOTH = BAR_MODE_HIDE | (BAR_MODE_HIDE << 2);

    private BarPolicy() {}

    public static int sanitizeBarMode(int mode) {
        return (mode == BAR_MODE_SHOW || mode == BAR_MODE_HIDE) ? mode : BAR_MODE_DEFAULT;
    }

    public static int packBarModes(int statusMode, int navMode) {
        return sanitizeBarMode(statusMode) | (sanitizeBarMode(navMode) << 2);
    }

    public static int unpackStatusBarMode(int packed) { return sanitizeBarMode(packed & 0x3); }
    public static int unpackNavBarMode(int packed) { return sanitizeBarMode((packed >> 2) & 0x3); }

    public static int getAppBarPackedMode(Map<String, Integer> appBarModes, String pkg) {
        if (pkg == null || pkg.isEmpty() || appBarModes == null) return BAR_PACKED_DEFAULT;
        Integer v = appBarModes.get(pkg);
        return v != null ? packBarModes(unpackStatusBarMode(v), unpackNavBarMode(v)) : BAR_PACKED_DEFAULT;
    }

    public static Map<String, Integer> normalizeModes(Map<String, Integer> modes) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (modes == null) return out;
        for (Map.Entry<String, Integer> e : modes.entrySet()) {
            if (out.size() >= MAX_APP_BAR_RULES) break;
            if (!ActionSpec.isValidPackageName(e.getKey()) || e.getValue() == null) continue;
            int packed = packBarModes(unpackStatusBarMode(e.getValue()), unpackNavBarMode(e.getValue()));
            if (packed != BAR_PACKED_DEFAULT) out.put(e.getKey(), packed);
        }
        return out;
    }

    public static boolean hasPerAppStatusHide(Map<String, Integer> appBarModes) {
        if (appBarModes == null) return false;
        for (Integer packed : appBarModes.values()) {
            if (packed != null && unpackStatusBarMode(packed) == BAR_MODE_HIDE) return true;
        }
        return false;
    }

    public static boolean hasPerAppNavHide(Map<String, Integer> appBarModes) {
        if (appBarModes == null) return false;
        for (Integer packed : appBarModes.values()) {
            if (packed != null && unpackNavBarMode(packed) == BAR_MODE_HIDE) return true;
        }
        return false;
    }

    public static boolean shouldHideStatusBar(
            boolean globalHideStatus, Map<String, Integer> appBarModes, String pkg) {
        int mode = unpackStatusBarMode(getAppBarPackedMode(appBarModes, pkg));
        return mode == BAR_MODE_HIDE || (mode != BAR_MODE_SHOW && globalHideStatus);
    }

    public static boolean shouldHideNavBar(
            boolean globalHideNav, Map<String, Integer> appBarModes, String pkg) {
        int mode = unpackNavBarMode(getAppBarPackedMode(appBarModes, pkg));
        return mode == BAR_MODE_HIDE || (mode != BAR_MODE_SHOW && globalHideNav);
    }
}
