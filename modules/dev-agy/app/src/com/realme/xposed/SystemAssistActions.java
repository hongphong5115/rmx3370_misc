package com.realme.xposed;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;
import de.robv.android.xposed.XposedHelpers;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.io.Closeable;
import java.util.List;

/** Launches Gemini Float, Circle to Search (Omni), Wallet popup, and GMS MLKit QR Scanner. */
final class SystemAssistActions {

    private static final int SHOW_SOURCE_ASSIST_GESTURE = 4;
    private static final int SHOW_FLAGS_CTS = 7;

    private SystemAssistActions() {}

    static boolean launchGeminiFloat(
            Context ctx, ClassLoader cl, Object assistManager, Bundle assistBundle, boolean allowStockPassthrough) {
        if (!allowStockPassthrough) SystemQuickActions.collapsePanels(cl);
        try {
            Object am = assistManager != null ? assistManager
                    : SystemQuickActions.getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ASSIST_MANAGER);
            if (am != null) {
                Bundle args = assistBundle != null ? assistBundle : new Bundle();
                if (XposedHelpers.callMethod(am, "getAssistInfo") != null) {
                    if (allowStockPassthrough) return false;
                    XposedHelpers.callMethod(am, "startAssist", args);
                    return true;
                }
                Object au = XposedHelpers.getObjectField(am, "mAssistUtils");
                if (au != null) {
                    XposedHelpers.callMethod(au, "showSessionForActiveService", args, SHOW_SOURCE_ASSIST_GESTURE, null, null);
                    return true;
                }
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-gemini", "launchGeminiFloat err", t); }
        AppShortcutLauncher.launchPackage(ctx, cl, ConfigStore.PKG_GEMINI);
        return true;
    }

    static void launchCircleToSearch(Context ctx, ClassLoader cl, Object assistManager) {
        Bundle args = new Bundle();
        args.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
        args.putInt("omni.entry_point", 1);

        boolean invoked = false;
        try {
            Object am = assistManager != null ? assistManager
                    : SystemQuickActions.getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ASSIST_MANAGER);
            Object au = am != null ? XposedHelpers.getObjectField(am, "mAssistUtils") : null;
            if (au != null && Boolean.TRUE.equals(
                    XposedHelpers.callMethod(au, "showSessionForActiveService", args, SHOW_FLAGS_CTS, null, null))) {
                invoked = true;
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-cts-au", "AssistUtils CTS err", t); }

        if (!invoked) {
            try {
                Class<?> sm = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_SERVICE_MANAGER);
                IBinder binder = sm != null ? (IBinder) XposedHelpers.callStaticMethod(sm, "getService", "voiceinteraction") : null;
                Class<?> stub = binder != null ? ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_VIMS_STUB) : null;
                Object vims = stub != null ? XposedHelpers.callStaticMethod(stub, "asInterface", binder) : null;
                if (vims != null && Boolean.TRUE.equals(XposedHelpers.callMethod(
                        vims, "showSessionFromSession",
                        new Class<?>[]{IBinder.class, Bundle.class, int.class}, null, args, SHOW_FLAGS_CTS))) {
                    invoked = true;
                }
            } catch (Throwable t) { ReflectCache.logOnce("act-cts-vims", "VIMS CTS err", t); }
        }
        if (!invoked) {
            SystemQuickActions.toast(ctx, "Cannot open Circle to Search — check Google assistant & Vector scope");
        }
    }

    static void launchWalletPopup(Context ctx, ClassLoader cl) {
        SystemQuickActions.collapsePanels(cl);
        try {
            Class<?> actCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_WALLET_ACTIVITY);
            Class<?> cliCls = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_QUICK_ACCESS_WALLET_CLIENT);
            if (actCls != null && cliCls != null) {
                Object client = XposedHelpers.callStaticMethod(cliCls, "create", ctx);
                boolean avail = false;
                try {
                    avail = client != null
                            && Boolean.TRUE.equals(XposedHelpers.callMethod(client, "isWalletServiceAvailable"))
                            && Boolean.TRUE.equals(XposedHelpers.callMethod(client, "isWalletFeatureAvailable"));
                } finally {
                    closeQuietly(client);
                }
                if (avail) {
                    Intent i = new Intent(ctx, actCls).setAction(Intent.ACTION_VIEW)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    Object starter = SystemQuickActions.getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ACTIVITY_STARTER);
                    if (starter != null) XposedHelpers.callMethod(starter, "startActivity", i, true);
                    else SystemQuickActions.startActivitySafe(ctx, cl, i, false);
                    return;
                }
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-wallet", "Wallet overlay err", t); }
        AppShortcutLauncher.launchPackage(ctx, cl, ConfigStore.PKG_WALLET);
    }

    static void launchGmsQrScanner(Context ctx, ClassLoader cl) {
        SystemQuickActions.collapsePanels(cl);
        Intent intent = new Intent(ConfigStore.ACTION_INTENT_GMS_QR_SCAN)
                .setComponent(new ComponentName(ConfigStore.PKG_GMS, ConfigStore.GMS_QR_SCANNER_ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            List<ResolveInfo> matches = ctx.getPackageManager()
                    .queryIntentActivities(intent, ColorOs13Symbols.MATCH_GMS_QR_SCANNER_FLAGS);
            if (matches == null || matches.isEmpty()) {
                SystemQuickActions.toast(ctx, "GMS QR scanner not found");
                return;
            }
        } catch (RuntimeException e) { ReflectCache.logOnce("act-qr-query", "GMS QR query err", e); }
        SystemQuickActions.startActivitySafe(ctx, cl, intent, true);
    }

    private static void closeQuietly(Object obj) {
        try {
            if (obj instanceof Closeable) ((Closeable) obj).close();
            else if (obj instanceof AutoCloseable) ((AutoCloseable) obj).close();
        } catch (Exception e) { ReflectCache.logOnce("act-close", "Close err", e); }
    }
}
