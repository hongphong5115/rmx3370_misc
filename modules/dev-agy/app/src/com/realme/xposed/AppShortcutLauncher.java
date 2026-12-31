package com.realme.xposed;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.XmlResourceParser;
import android.net.Uri;
import android.os.Process;
import android.os.UserHandle;
import android.text.TextUtils;
import de.robv.android.xposed.XposedHelpers;
import com.realme.xposed.common.ReflectCache;
import java.io.IOException;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Launches applications and app shortcuts from SystemUI with same-package static shortcut containment. */
final class AppShortcutLauncher {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    private AppShortcutLauncher() {}

    static void launchPackage(Context ctx, ClassLoader cl, String pkg) {
        if (ctx == null || TextUtils.isEmpty(pkg)) return;
        Intent intent = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent == null) { SystemQuickActions.toast(ctx, "App not found: " + pkg); return; }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        SystemQuickActions.collapsePanels(cl);
        SystemQuickActions.startActivitySafe(ctx, cl, intent, true);
    }

    static void launchShortcut(Context ctx, ClassLoader cl, String pkg, String shortcutId) {
        if (ctx == null || TextUtils.isEmpty(pkg) || TextUtils.isEmpty(shortcutId)) return;
        SystemQuickActions.collapsePanels(cl);
        try {
            LauncherApps la = (LauncherApps) ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (la != null) {
                la.startShortcut(pkg, shortcutId, null, null, currentUserHandle());
                return;
            }
        } catch (RuntimeException e) { ReflectCache.logOnce("shortcut-la:" + pkg, "startShortcut err", e); }

        Context safeCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        SystemQuickActions.runAsync(() -> {
            Intent fallback = resolveStaticShortcutIntent(safeCtx, pkg, shortcutId);
            SystemQuickActions.MAIN_HANDLER.post(() -> {
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    SystemQuickActions.startActivitySafe(safeCtx, cl, fallback, true);
                } else {
                    launchPackage(safeCtx, cl, pkg);
                }
            });
        });
    }

    private static UserHandle currentUserHandle() {
        try {
            Object rawId = XposedHelpers.callStaticMethod(ActivityManager.class, "getCurrentUser");
            if (rawId instanceof Integer && (Integer) rawId >= 0) {
                Object uh = XposedHelpers.callStaticMethod(UserHandle.class, "of", rawId);
                if (uh instanceof UserHandle) return (UserHandle) uh;
            }
        } catch (Throwable t) { ReflectCache.logOnce("shortcut-user", "currentUserHandle err", t); }
        return Process.myUserHandle();
    }

    private static Intent resolveStaticShortcutIntent(Context ctx, String pkg, String shortcutId) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
        List<ResolveInfo> list = pm.queryIntentActivities(main, PackageManager.MATCH_ALL | PackageManager.GET_META_DATA);
        if (list == null) return null;
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri.activityInfo;
            int resId = (ai != null && ai.metaData != null) ? ai.metaData.getInt("android.app.shortcuts", 0) : 0;
            if (resId == 0) continue;
            Intent found = parseShortcutXml(pm, pkg, resId, shortcutId);
            if (found != null) return found;
        }
        return null;
    }

    private static Intent parseShortcutXml(PackageManager pm, String pkg, int resId, String shortcutId) {
        try (XmlResourceParser p = pm.getResourcesForApplication(pkg).getXml(resId)) {
            boolean matched = false;
            Intent matchedIntent = null;
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    if ("shortcut".equals(tag)) {
                        matched = shortcutId.equals(p.getAttributeValue(ANDROID_NS, "shortcutId"));
                        matchedIntent = null;
                    } else if (matched && "intent".equals(tag)) {
                        matchedIntent = buildContainedIntent(p, pkg);
                    } else if (matched && matchedIntent != null && "extra".equals(tag)) {
                        String n = p.getAttributeValue(ANDROID_NS, "name");
                        String v = p.getAttributeValue(ANDROID_NS, "value");
                        if (!TextUtils.isEmpty(n) && v != null) matchedIntent.putExtra(n, v);
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    if ("intent".equals(p.getName()) && matched && matchedIntent != null) return matchedIntent;
                    if ("shortcut".equals(p.getName())) { matched = false; matchedIntent = null; }
                }
            }
        } catch (PackageManager.NameNotFoundException | XmlPullParserException | IOException | RuntimeException e) {
            ReflectCache.logOnce("shortcut-xml:" + pkg, "parseShortcutXml err", e);
        }
        return null;
    }

    private static Intent buildContainedIntent(XmlResourceParser p, String ownerPkg) {
        String targetPkg = p.getAttributeValue(ANDROID_NS, "targetPackage");
        if (!TextUtils.isEmpty(targetPkg) && !ownerPkg.equals(targetPkg)) {
            ReflectCache.logOnce("shortcut-xpkg:" + ownerPkg, "Blocked cross-package shortcut -> " + targetPkg, null);
            return null;
        }
        String action = p.getAttributeValue(ANDROID_NS, "action");
        String targetCls = p.getAttributeValue(ANDROID_NS, "targetClass");
        String data = p.getAttributeValue(ANDROID_NS, "data");
        Intent intent = new Intent(TextUtils.isEmpty(action) ? Intent.ACTION_VIEW : action);
        if (!TextUtils.isEmpty(targetCls)) intent.setComponent(new ComponentName(ownerPkg, targetCls));
        else intent.setPackage(ownerPkg);
        if (!TextUtils.isEmpty(data)) intent.setData(Uri.parse(data));
        return intent;
    }
}
