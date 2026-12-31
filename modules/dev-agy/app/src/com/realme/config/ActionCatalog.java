package com.realme.config;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.ShortcutInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.Process;
import android.text.TextUtils;
import android.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Action catalog for built-ins, 3rd-party QS Tiles, launchable Apps, and App Shortcuts. */
public final class ActionCatalog {

    public static final int CATEGORY_BUILTIN = 0;
    public static final int CATEGORY_TILES = 1;
    public static final int CATEGORY_APPS = 2;
    public static final int CATEGORY_SHORTCUTS = 3;

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    public static final class ActionItem {
        public final String spec, label, subtitle;
        public final int category;

        public ActionItem(String spec, String label, String subtitle, int category) {
            this.spec = spec;
            this.label = label;
            this.subtitle = subtitle;
            this.category = category;
        }
    }

    private static final List<ActionItem> BUILTIN_ACTIONS = Collections.unmodifiableList(Arrays.asList(
            new ActionItem(ActionSpec.ACTION_NONE, "None", "", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_GEMINI_FLOAT, "Gemini Float", "Floating assistant", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_CIRCLE_TO_SEARCH, "Circle to Search", "Native CTS (Google App)", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_WALLET_POPUP, "Wallet Popup", "Quick Access Wallet", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_GMS_QR_SCANNER, "QR Scanner (GMS)", "Google Play Services", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_POWER_MENU, "Power menu", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_WIFI, "Wi-Fi", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_VOLUME, "Volume", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_FLASHLIGHT, "Flashlight", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_SCREENSHOT, "Screenshot", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_LOCK_SCREEN, "Lock screen", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_EXPAND_PANEL, "Expand Action Center", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_BATTERY_SAVER, "Battery saver", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_GT_MODE, "GT Mode", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_BLUETOOTH, "Bluetooth", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_NFC, "NFC", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_DND, "Do Not Disturb", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_AUTO_ROTATE, "Auto-rotate", "Action Center", CATEGORY_BUILTIN),
            new ActionItem(ActionSpec.ACTION_QS_MEDIA, "Media", "Action Center", CATEGORY_BUILTIN)
    ));

    private ActionCatalog() {}

    public static List<ActionItem> getBuiltinActions() { return BUILTIN_ACTIONS; }

    public static List<ActionItem> scanThirdPartyTiles(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        List<ResolveInfo> services = pm.queryIntentServices(
                new Intent("android.service.quicksettings.action.QS_TILE"), PackageManager.MATCH_ALL);
        if (services == null) return Collections.emptyList();
        Map<String, ActionItem> dedup = new LinkedHashMap<>();
        for (ResolveInfo ri : services) {
            ServiceInfo si = ri.serviceInfo;
            if (si == null || !si.enabled || TextUtils.isEmpty(si.packageName) || TextUtils.isEmpty(si.name)
                    || !"android.permission.BIND_QUICK_SETTINGS_TILE".equals(si.permission)) {
                continue;
            }
            String spec = ActionSpec.PREFIX_TILE + si.packageName + "/" + si.name;
            if (!ActionSpec.isValid(spec) || dedup.containsKey(spec)) continue;
            CharSequence cs = ri.loadLabel(pm);
            String label = cs != null ? cs.toString().trim() : "";
            if (label.isEmpty()) {
                int dot = si.name.lastIndexOf('.');
                label = dot >= 0 ? si.name.substring(dot + 1) : si.name;
            }
            dedup.put(spec, new ActionItem(spec, label, getAppLabel(pm, si.packageName), CATEGORY_TILES));
        }
        List<ActionItem> out = new ArrayList<>(dedup.values());
        out.sort((a, b) -> {
            boolean al = a.spec.contains("com.luckyzyx.luckytool");
            boolean bl = b.spec.contains("com.luckyzyx.luckytool");
            if (al != bl) return al ? -1 : 1;
            int c = a.subtitle.compareToIgnoreCase(b.subtitle);
            return c != 0 ? c : a.label.compareToIgnoreCase(b.label);
        });
        return out;
    }

    public static List<ActionItem> scanLaunchableApps(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> acts = pm.queryIntentActivities(main, PackageManager.MATCH_ALL);
        if (acts == null) return Collections.emptyList();
        Map<String, ActionItem> dedup = new LinkedHashMap<>();
        for (ResolveInfo ri : acts) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || TextUtils.isEmpty(ai.packageName) || ActionSpec.PACKAGE_NAME.equals(ai.packageName)) {
                continue;
            }
            String spec = ActionSpec.PREFIX_APP + ai.packageName;
            if (!ActionSpec.isValid(spec) || dedup.containsKey(spec)) continue;
            CharSequence cs = ri.loadLabel(pm);
            String label = (cs != null && cs.length() > 0) ? cs.toString().trim() : ai.packageName;
            dedup.put(spec, new ActionItem(spec, label, ai.packageName, CATEGORY_APPS));
        }
        List<ActionItem> out = new ArrayList<>(dedup.values());
        out.sort(Comparator.comparing(a -> a.label.toLowerCase(Locale.ROOT)));
        return out;
    }

    public static List<ActionItem> scanAppShortcuts(Context ctx) {
        Map<String, ActionItem> dedup = new LinkedHashMap<>();
        PackageManager pm = ctx.getPackageManager();
        try {
            LauncherApps la = (LauncherApps) ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (la != null && la.hasShortcutHostPermission()) {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                                | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                                | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> shortcuts = la.getShortcuts(q, Process.myUserHandle());
                if (shortcuts != null) {
                    for (ShortcutInfo si : shortcuts) {
                        if (si == null || !si.isEnabled()) continue;
                        String pkg = si.getPackage(), id = si.getId();
                        if (!ActionSpec.isValidPackageName(pkg) || TextUtils.isEmpty(id)) continue;
                        String spec = ActionSpec.PREFIX_SHORTCUT + pkg + "/" + id;
                        if (!ActionSpec.isValid(spec)) continue;
                        CharSequence lbl = !TextUtils.isEmpty(si.getShortLabel()) ? si.getShortLabel() : si.getLongLabel();
                        String label = !TextUtils.isEmpty(lbl) ? lbl.toString().trim() : id;
                        dedup.put(spec, new ActionItem(spec, label, getAppLabel(pm, pkg), CATEGORY_SHORTCUTS));
                    }
                }
            }
        } catch (SecurityException | IllegalStateException e) {
            Log.w(ConfigStore.TAG, "LauncherApps shortcut query unavailable", e);
        }

        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> acts = pm.queryIntentActivities(main, PackageManager.MATCH_ALL | PackageManager.GET_META_DATA);
        if (acts != null) {
            for (ResolveInfo ri : acts) {
                ActivityInfo ai = ri.activityInfo;
                int resId = (ai != null && ai.metaData != null) ? ai.metaData.getInt("android.app.shortcuts", 0) : 0;
                if (resId != 0) readStaticShortcuts(pm, ai.packageName, resId, dedup, null);
            }
        }
        List<ActionItem> out = new ArrayList<>(dedup.values());
        out.sort((a, b) -> {
            int c = a.subtitle.compareToIgnoreCase(b.subtitle);
            return c != 0 ? c : a.label.compareToIgnoreCase(b.label);
        });
        return out;
    }

    public static String findBuiltinLabel(String spec) {
        if (TextUtils.isEmpty(spec)) return "None";
        for (ActionItem item : BUILTIN_ACTIONS) {
            if (item.spec.equals(spec)) return item.label;
        }
        return null;
    }

    public static String resolveActionLabel(Context ctx, String spec) {
        if (TextUtils.isEmpty(spec)) return "None";
        ActionSpec parsed = ActionSpec.parse(spec);
        if (parsed == null) return spec;
        if (parsed.type == ActionSpec.Type.NONE || parsed.type == ActionSpec.Type.BUILTIN) {
            String lbl = findBuiltinLabel(parsed.raw);
            return lbl != null ? lbl : parsed.raw;
        }
        PackageManager pm = ctx.getPackageManager();
        if (parsed.type == ActionSpec.Type.APP) return getAppLabel(pm, parsed.pkg);
        if (parsed.type == ActionSpec.Type.TILE) {
            try {
                CharSequence lbl = pm.getServiceInfo(new ComponentName(parsed.pkg, parsed.target), 0).loadLabel(pm);
                if (!TextUtils.isEmpty(lbl)) return lbl.toString().trim() + " · " + getAppLabel(pm, parsed.pkg);
            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                Log.w(ConfigStore.TAG, "Tile label lookup failed: " + parsed.raw, e);
            }
            int dot = parsed.target.lastIndexOf('.');
            return (dot >= 0 ? parsed.target.substring(dot + 1) : parsed.target) + " · " + getAppLabel(pm, parsed.pkg);
        }
        if (parsed.type == ActionSpec.Type.SHORTCUT) {
            String resolved = resolveStaticShortcutLabel(pm, parsed.pkg, parsed.target);
            return (!TextUtils.isEmpty(resolved) ? resolved : parsed.target) + " · " + getAppLabel(pm, parsed.pkg);
        }
        return spec;
    }

    private static String resolveStaticShortcutLabel(PackageManager pm, String pkg, String shortcutId) {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
        List<ResolveInfo> acts = pm.queryIntentActivities(main, PackageManager.MATCH_ALL | PackageManager.GET_META_DATA);
        if (acts == null) return null;
        for (ResolveInfo ri : acts) {
            ActivityInfo ai = ri.activityInfo;
            int resId = (ai != null && ai.metaData != null) ? ai.metaData.getInt("android.app.shortcuts", 0) : 0;
            if (resId == 0) continue;
            String found = readStaticShortcuts(pm, pkg, resId, null, shortcutId);
            if (!TextUtils.isEmpty(found)) return found;
        }
        return null;
    }

    private static String readStaticShortcuts(
            PackageManager pm, String pkg, int xmlResId, Map<String, ActionItem> out, String targetId) {
        try {
            Resources res = pm.getResourcesForApplication(pkg);
            try (XmlResourceParser parser = res.getXml(xmlResId)) {
                String appLabel = out != null ? getAppLabel(pm, pkg) : null;
                for (int ev = parser.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = parser.next()) {
                    if (ev != XmlPullParser.START_TAG || !"shortcut".equals(parser.getName())) continue;
                    String id = parser.getAttributeValue(ANDROID_NS, "shortcutId");
                    if (targetId != null) {
                        if (targetId.equals(id)) {
                            String lbl = resolveShortcutLabel(res, parser, null);
                            if (!TextUtils.isEmpty(lbl)) return lbl;
                        }
                    } else if (out != null && !TextUtils.isEmpty(id)
                            && !"false".equalsIgnoreCase(parser.getAttributeValue(ANDROID_NS, "enabled"))) {
                        String spec = ActionSpec.PREFIX_SHORTCUT + pkg + "/" + id;
                        if (!ActionSpec.isValid(spec)) continue;
                        out.putIfAbsent(spec, new ActionItem(spec, resolveShortcutLabel(res, parser, id), appLabel, CATEGORY_SHORTCUTS));
                    }
                }
            }
        } catch (PackageManager.NameNotFoundException | XmlPullParserException | IOException | RuntimeException e) {
            Log.w(ConfigStore.TAG, "Static shortcut parse failed for " + pkg, e);
        }
        return null;
    }

    private static String resolveShortcutLabel(Resources res, XmlResourceParser p, String fallback) {
        String lbl = resolveXmlTextAttr(res, p, "shortcutShortLabel");
        if (TextUtils.isEmpty(lbl)) lbl = resolveXmlTextAttr(res, p, "shortcutLongLabel");
        return !TextUtils.isEmpty(lbl) ? lbl : fallback;
    }

    private static String resolveXmlTextAttr(Resources res, XmlResourceParser p, String attr) {
        int resId = p.getAttributeResourceValue(ANDROID_NS, attr, 0);
        if (resId != 0) {
            try { return res.getString(resId).trim(); } catch (Resources.NotFoundException ignored) {}
        }
        String raw = p.getAttributeValue(ANDROID_NS, attr);
        return raw != null ? raw.trim() : "";
    }

    public static String getAppLabel(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (!TextUtils.isEmpty(cs)) return cs.toString().trim();
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            Log.w(ConfigStore.TAG, "App label lookup failed for " + pkg, e);
        }
        return pkg;
    }
}
