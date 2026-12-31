package com.realme.config;

import java.util.Objects;

/** Pure-Java typed representation and validator for action specs. */
public final class ActionSpec {

    public enum Type { NONE, BUILTIN, TILE, APP, SHORTCUT }

    public static final String PACKAGE_NAME = "com.realme";

    public static final String ACTION_NONE = "none";
    public static final String ACTION_GEMINI_FLOAT = "gemini_float";
    public static final String ACTION_CIRCLE_TO_SEARCH = "circle_to_search";
    public static final String ACTION_WALLET_POPUP = "wallet_popup";
    public static final String ACTION_GMS_QR_SCANNER = "gms_qr_scanner";

    public static final String ACTION_QS_POWER_MENU = "qs_power_menu";
    public static final String ACTION_QS_WIFI = "qs_wifi";
    public static final String ACTION_QS_VOLUME = "qs_volume";
    public static final String ACTION_QS_FLASHLIGHT = "qs_flashlight";
    public static final String ACTION_QS_SCREENSHOT = "qs_screenshot";
    public static final String ACTION_QS_LOCK_SCREEN = "qs_lock_screen";
    public static final String ACTION_QS_EXPAND_PANEL = "qs_expand_panel";
    public static final String ACTION_QS_BATTERY_SAVER = "qs_battery_saver";
    public static final String ACTION_QS_GT_MODE = "qs_gt_mode";
    public static final String ACTION_QS_BLUETOOTH = "qs_bluetooth";
    public static final String ACTION_QS_NFC = "qs_nfc";
    public static final String ACTION_QS_DND = "qs_dnd";
    public static final String ACTION_QS_AUTO_ROTATE = "qs_auto_rotate";
    public static final String ACTION_QS_MEDIA = "qs_media";

    public static final String PREFIX_APP = "app:";
    public static final String PREFIX_SHORTCUT = "shortcut:";
    public static final String PREFIX_TILE = "tile:";
    public static final int MAX_SPEC_LENGTH = 320;

    public final Type type;
    public final String raw;
    public final String pkg;
    public final String target;

    private ActionSpec(Type type, String raw, String pkg, String target) {
        this.type = type;
        this.raw = raw;
        this.pkg = pkg;
        this.target = target;
    }

    public static ActionSpec parse(String spec) {
        if (spec == null || spec.isEmpty() || spec.length() > MAX_SPEC_LENGTH) return null;
        if (ACTION_NONE.equals(spec)) return new ActionSpec(Type.NONE, spec, "", "");
        if (isBuiltinAction(spec)) return new ActionSpec(Type.BUILTIN, spec, "", "");
        if (spec.startsWith(PREFIX_APP)) {
            String pkg = spec.substring(PREFIX_APP.length());
            return isValidPackageName(pkg) ? new ActionSpec(Type.APP, spec, pkg, "") : null;
        }
        if (spec.startsWith(PREFIX_TILE)) {
            String rest = spec.substring(PREFIX_TILE.length());
            int slash = rest.indexOf('/');
            if (slash <= 0 || slash >= rest.length() - 1) return null;
            String pkg = rest.substring(0, slash), cls = rest.substring(slash + 1);
            return (isValidPackageName(pkg) && isValidClassName(cls))
                    ? new ActionSpec(Type.TILE, spec, pkg, cls) : null;
        }
        if (spec.startsWith(PREFIX_SHORTCUT)) {
            String rest = spec.substring(PREFIX_SHORTCUT.length());
            int slash = rest.indexOf('/');
            if (slash <= 0 || slash >= rest.length() - 1) return null;
            String pkg = rest.substring(0, slash), id = rest.substring(slash + 1);
            return (isValidPackageName(pkg) && !id.isEmpty() && id.length() <= 160
                    && id.indexOf('\n') < 0 && id.indexOf('\r') < 0 && id.indexOf('\0') < 0)
                    ? new ActionSpec(Type.SHORTCUT, spec, pkg, id) : null;
        }
        return null;
    }

    public static boolean isValid(String spec) { return parse(spec) != null; }

    public static String sanitize(String action, String fallback) { return isValid(action) ? action : fallback; }

    public static boolean isBuiltinAction(String spec) {
        if (spec == null) return false;
        switch (spec) {
            case ACTION_GEMINI_FLOAT:
            case ACTION_CIRCLE_TO_SEARCH:
            case ACTION_WALLET_POPUP:
            case ACTION_GMS_QR_SCANNER:
            case ACTION_QS_POWER_MENU:
            case ACTION_QS_WIFI:
            case ACTION_QS_VOLUME:
            case ACTION_QS_FLASHLIGHT:
            case ACTION_QS_SCREENSHOT:
            case ACTION_QS_LOCK_SCREEN:
            case ACTION_QS_EXPAND_PANEL:
            case ACTION_QS_BATTERY_SAVER:
            case ACTION_QS_GT_MODE:
            case ACTION_QS_BLUETOOTH:
            case ACTION_QS_NFC:
            case ACTION_QS_DND:
            case ACTION_QS_AUTO_ROTATE:
            case ACTION_QS_MEDIA:
                return true;
            default:
                return false;
        }
    }

    public static boolean isTrackableForegroundPackage(String pkg) {
        return pkg != null && !pkg.isEmpty() && !"com.android.systemui".equals(pkg) && !"android".equals(pkg);
    }

    public static boolean isValidPackageName(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.length() > 160) return false;
        for (int i = 0; i < pkg.length(); i++) {
            char ch = pkg.charAt(i);
            if (!((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '.' || ch == '_')) {
                return false;
            }
        }
        return pkg.indexOf('.') > 0 && !pkg.endsWith(".") && !pkg.contains("..");
    }

    public static boolean isValidClassName(String cls) {
        if (cls == null || cls.isEmpty() || cls.length() > 220) return false;
        for (int i = 0; i < cls.length(); i++) {
            char ch = cls.charAt(i);
            if (!((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '.' || ch == '_' || ch == '$')) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ActionSpec)) return false;
        ActionSpec t = (ActionSpec) o;
        return type == t.type && raw.equals(t.raw) && pkg.equals(t.pkg) && target.equals(t.target);
    }

    @Override public int hashCode() { return Objects.hash(type, raw, pkg, target); }
    @Override public String toString() { return raw; }
}
