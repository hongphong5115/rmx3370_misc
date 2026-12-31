package com.realme.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.Log;
import com.realme.config.ConfigStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared background app discovery helper for PerAppBlacklistSheet and PerAppRotationSheet. */
final class InstalledAppsLoader {

    static final class AppEntry {
        final String pkg, label;
        final Drawable icon;
        final boolean isHomeLauncher, isDefaultHome;

        AppEntry(String pkg, String label, Drawable icon, boolean home, boolean defHome) {
            this.pkg = pkg; this.label = label; this.icon = icon;
            this.isHomeLauncher = home; this.isDefaultHome = defHome;
        }
    }

    private InstalledAppsLoader() {}

    static List<AppEntry> loadWithHomeLaunchers(Context appCtx, Set<String> customSnap, boolean excludeSysUi) {
        PackageManager pm = appCtx.getPackageManager();
        Map<String, AppEntry> dedup = new LinkedHashMap<>();
        String defaultHome = resolveDefaultHome(pm);

        List<ResolveInfo> homes = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL);
        if (homes != null) {
            for (ResolveInfo ri : homes) {
                ActivityInfo ai = ri.activityInfo;
                if (ai == null || TextUtils.isEmpty(ai.packageName)) continue;
                String pkg = ai.packageName;
                if (ConfigStore.PACKAGE_NAME.equals(pkg) || "android".equals(pkg)
                        || ConfigStore.PKG_SETTINGS.equals(pkg)
                        || (excludeSysUi && ConfigStore.PKG_SYSTEMUI.equals(pkg))
                        || dedup.containsKey(pkg)) continue;
                boolean isDef = pkg.equals(defaultHome);
                dedup.put(pkg, new AppEntry(pkg, formatHomeLabel(safeLabel(pm, ri, pkg), pkg, isDef),
                        safeIcon(pm, ri), true, isDef));
            }
        }

        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL);
        if (apps != null) {
            for (ResolveInfo ri : apps) {
                ActivityInfo ai = ri.activityInfo;
                if (ai == null || TextUtils.isEmpty(ai.packageName)) continue;
                String pkg = ai.packageName;
                if (ConfigStore.PACKAGE_NAME.equals(pkg) || dedup.containsKey(pkg)
                        || (excludeSysUi && ("android".equals(pkg) || ConfigStore.PKG_SYSTEMUI.equals(pkg)))) continue;
                dedup.put(pkg, new AppEntry(pkg, safeLabel(pm, ri, pkg), safeIcon(pm, ri), false, false));
            }
        }

        for (String pkg : customSnap) {
            if (!dedup.containsKey(pkg) && !ConfigStore.PACKAGE_NAME.equals(pkg)) {
                dedup.put(pkg, loadMetadata(pm, pkg, pkg.equals(defaultHome)));
            }
        }

        List<AppEntry> sorted = new ArrayList<>(dedup.values());
        sorted.sort((a, b) -> {
            if (a.isDefaultHome != b.isDefaultHome) return a.isDefaultHome ? -1 : 1;
            boolean ac = customSnap.contains(a.pkg), bc = customSnap.contains(b.pkg);
            if (ac != bc) return ac ? -1 : 1;
            if (a.isHomeLauncher != b.isHomeLauncher) return a.isHomeLauncher ? -1 : 1;
            return a.label.compareToIgnoreCase(b.label);
        });
        return sorted;
    }

    static boolean matchesSearch(AppEntry e, String q) {
        return q.isEmpty() || e.label.toLowerCase(Locale.ROOT).contains(q)
                || e.pkg.toLowerCase(Locale.ROOT).contains(q)
                || (e.isHomeLauncher && ("launcher".contains(q) || "home".contains(q)));
    }

    private static String resolveDefaultHome(PackageManager pm) {
        try {
            ResolveInfo ri = pm.resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            String pkg = (ri != null && ri.activityInfo != null) ? ri.activityInfo.packageName : null;
            if (!TextUtils.isEmpty(pkg) && !"android".equals(pkg) && !ConfigStore.PKG_SETTINGS.equals(pkg)) return pkg;
        } catch (RuntimeException e) { Log.w(ConfigStore.TAG, "Default home lookup failed", e); }
        return null;
    }

    private static String formatHomeLabel(String raw, String pkg, boolean isDef) {
        String low = raw.toLowerCase(Locale.ROOT);
        if (isDef) return (low.contains("home") || raw.isEmpty() || pkg.equals(raw)) ? "Home (Launcher)" : ("Home (" + raw + ")");
        return low.contains("launcher") ? raw : (raw + " (Launcher)");
    }

    private static AppEntry loadMetadata(PackageManager pm, String pkg, boolean isDef) {
        String label = pkg;
        Drawable ic = null;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence l = pm.getApplicationLabel(ai);
            if (!TextUtils.isEmpty(l)) label = l.toString().trim();
            ic = pm.getApplicationIcon(ai);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { Log.w(ConfigStore.TAG, "Metadata err: " + pkg, e); }
        return new AppEntry(pkg, label, ic, isDef, isDef);
    }

    private static String safeLabel(PackageManager pm, ResolveInfo ri, String fallback) {
        try {
            CharSequence l = ri.loadLabel(pm);
            if (!TextUtils.isEmpty(l)) return l.toString().trim();
        } catch (RuntimeException ignored) {}
        return fallback;
    }

    private static Drawable safeIcon(PackageManager pm, ResolveInfo ri) {
        try { return ri.loadIcon(pm); } catch (RuntimeException ignored) { return null; }
    }
}
