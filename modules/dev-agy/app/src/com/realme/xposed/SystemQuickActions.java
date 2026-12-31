package com.realme.xposed;

import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Toast;
import de.robv.android.xposed.XposedHelpers;
import com.realme.config.ConfigStore;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/** Built-in SystemUI quick controls and shared SystemUI dependency/activity/toast utilities. */
final class SystemQuickActions {

    static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile WeakReference<Object> sGlobalActionsRef;
    private static volatile Method sDependencyGetMethod;
    private static final ConcurrentHashMap<String, Class<?>> sClassCache = new ConcurrentHashMap<>();

    private SystemQuickActions() {}

    static void setGlobalActionsComponent(Object c) {
        sGlobalActionsRef = c != null ? new WeakReference<>(c) : null;
    }

    static void runAsync(Runnable task) {
        Handler bg = SystemUiHook.CONFIG.getBackgroundHandler();
        if (bg != null) bg.post(task); else task.run();
    }

    static void wakeScreenIfNeeded(Context ctx) {
        if (ctx == null) return;
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) {
                XposedHelpers.callMethod(pm, "wakeUp", SystemClock.uptimeMillis(), 4, "com.realme:action");
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-wake", "wakeScreen err", t); }
    }

    static Object getSysUiDependency(ClassLoader cl, String className) {
        if (cl == null || className == null) return null;
        if (sDependencyGetMethod == null) {
            Class<?> dep = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_DEPENDENCY);
            if (dep == null) return null;
            sDependencyGetMethod = ReflectCache.findMethod(dep, "get", Class.class);
        }
        Class<?> target = sClassCache.computeIfAbsent(className, k -> ReflectCache.findClass(cl, k));
        return (sDependencyGetMethod != null && target != null)
                ? ReflectCache.invoke(sDependencyGetMethod, null, target) : null;
    }

    static void collapsePanels(ClassLoader cl) {
        Object cq = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_COMMAND_QUEUE);
        if (cq != null) {
            try { XposedHelpers.callMethod(cq, "animateCollapsePanels"); }
            catch (Throwable t) { ReflectCache.logOnce("act-collapse", "collapsePanels err", t); }
        }
    }

    static void startActivitySafe(Context ctx, ClassLoader cl, Intent intent, boolean dismissKeyguard) {
        try {
            Object starter = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ACTIVITY_STARTER);
            if (starter != null) {
                if (dismissKeyguard) XposedHelpers.callMethod(starter, "postStartActivityDismissingKeyguard", intent, 0);
                else XposedHelpers.callMethod(starter, "startActivity", intent, false);
                return;
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-starter", "ActivityStarter err", t); }
        try {
            XposedHelpers.callMethod(ctx, "startActivityAsUser", intent, XposedHelpers.getStaticObjectField(UserHandle.class, "CURRENT"));
        } catch (Throwable t) {
            try { ctx.startActivity(intent); }
            catch (RuntimeException e2) { ReflectCache.logOnce("act-start", "startActivitySafe err", e2); }
        }
    }

    static void showPowerMenu() {
        Object ga = sGlobalActionsRef != null ? sGlobalActionsRef.get() : null;
        if (ga != null) {
            try { XposedHelpers.callMethod(ga, "handleShowGlobalActionsMenu"); }
            catch (Throwable t) { ReflectCache.logOnce("act-powermenu", "showPowerMenu err", t); }
        }
    }

    static void toggleWifi(Context ctx) {
        WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            runAsync(() -> {
                try { XposedHelpers.callMethod(wm, "setWifiEnabled", !wm.isWifiEnabled()); }
                catch (Throwable t) { ReflectCache.logOnce("act-wifi", "toggleWifi err", t); }
            });
        }
    }

    static void showVolumePanel(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
        } catch (RuntimeException e) { ReflectCache.logOnce("act-vol", "showVolumePanel err", e); }
    }

    static void toggleFlashlight(ClassLoader cl) {
        try {
            Object fc = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_FLASHLIGHT_CTRL);
            if (fc != null) XposedHelpers.callMethod(fc, "setFlashlight", !Boolean.TRUE.equals(XposedHelpers.callMethod(fc, "isEnabled")));
        } catch (Throwable t) { ReflectCache.logOnce("act-flash", "toggleFlashlight err", t); }
    }

    static void takeScreenshot(Context ctx, ClassLoader cl) {
        collapsePanels(cl);
        MAIN_HANDLER.postDelayed(() -> {
            try {
                Class<?> utils = ReflectCache.findClass(cl, ColorOs13Symbols.SYSUI_OPLUS_LONGSHOT_UTILS);
                Object sm = utils != null ? XposedHelpers.callStaticMethod(utils, "getScreenshotManager", ctx) : null;
                if (sm != null) {
                    Bundle b = new Bundle();
                    b.putString("screenshot_source", "systemQuickTile");
                    b.putBoolean("statusbar_visible", false);
                    b.putBoolean("navigationbar_visible", false);
                    b.putBoolean("global_action_visible", false);
                    b.putBoolean("screenshot_orientation",
                            ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
                    XposedHelpers.callMethod(sm, "takeScreenshot", b);
                }
            } catch (Throwable t) { ReflectCache.logOnce("act-ss", "takeScreenshot err", t); }
        }, 180L);
    }

    static void lockScreen(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null) XposedHelpers.callMethod(pm, "goToSleep", SystemClock.uptimeMillis());
        } catch (Throwable t) { ReflectCache.logOnce("act-lock", "lockScreen err", t); }
    }

    static void expandSettingsPanel(ClassLoader cl) {
        try {
            Object cq = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_COMMAND_QUEUE);
            if (cq != null) XposedHelpers.callMethod(cq, "animateExpandSettingsPanel", (Object) null);
        } catch (Throwable t) { ReflectCache.logOnce("act-expand", "expandSettingsPanel err", t); }
    }

    static void toggleBatterySaver(Context ctx, ClassLoader cl) {
        try {
            Object bc = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_BATTERY_CTRL);
            if (bc != null) {
                boolean next = !Boolean.TRUE.equals(XposedHelpers.callMethod(bc, "isPowerSave"));
                if (next && ctx != null) sendGtModeBroadcast(ctx, false);
                XposedHelpers.callMethod(bc, "setPowerSaveMode", next);
                toast(ctx, next ? "Battery saver: ON" : "Battery saver: OFF");
                return;
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-bs-bc", "toggleBatterySaver BC err", t); }
        try {
            PowerManager pm = ctx != null ? (PowerManager) ctx.getSystemService(Context.POWER_SERVICE) : null;
            if (pm != null) {
                boolean next = !pm.isPowerSaveMode();
                if (next) sendGtModeBroadcast(ctx, false);
                XposedHelpers.callMethod(pm, "setPowerSaveModeEnabled", next);
                toast(ctx, next ? "Battery saver: ON" : "Battery saver: OFF");
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-bs-pm", "toggleBatterySaver PM err", t); }
    }

    private static void sendGtModeBroadcast(Context ctx, boolean open) {
        try {
            if (!open && Settings.System.getInt(ctx.getContentResolver(), "gt_mode_state_setting", 0) == 0) return;
            Intent intent = new Intent(open ? "gt_mode_broadcast_intent_open_action" : "gt_mode_broadcast_intent_close_action")
                    .setComponent(new ComponentName(ColorOs13Symbols.SYSUI_GT_MODE_PKG, ColorOs13Symbols.SYSUI_GT_MODE_RECEIVER_CLS))
                    .addFlags(ColorOs13Symbols.FLAG_RECEIVER_INCLUDE_BACKGROUND);
            ctx.sendBroadcast(intent);
        } catch (RuntimeException e) { ReflectCache.logOnce("act-gt", "sendGtModeBroadcast err", e); }
    }

    static void toggleGtMode(Context ctx) {
        if (CustomTileTrigger.triggerExistingHostTile(ColorOs13Symbols.SYSUI_GT_MODE_PKG, ColorOs13Symbols.SYSUI_GT_MODE_TILE_CLS)) {
            return;
        }
        try {
            boolean nextOn = Settings.System.getInt(ctx.getContentResolver(), "gt_mode_state_setting", 0) == 0;
            sendGtModeBroadcast(ctx, nextOn);
            toast(ctx, nextOn ? "GT Mode: ON" : "GT Mode: OFF");
        } catch (RuntimeException e) {
            ReflectCache.logOnce("act-gt-toggle", "toggleGtMode err", e);
            CustomTileTrigger.triggerCustomTile(ctx, ColorOs13Symbols.SYSUI_GT_MODE_PKG, ColorOs13Symbols.SYSUI_GT_MODE_TILE_CLS);
        }
    }

    static void toggleBluetooth(ClassLoader cl) {
        try {
            Object bc = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_BLUETOOTH_CTRL);
            if (bc != null) {
                XposedHelpers.callMethod(bc, "setBluetoothEnabled", !Boolean.TRUE.equals(XposedHelpers.callMethod(bc, "isBluetoothEnabled")));
                return;
            }
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a != null) { if (a.isEnabled()) a.disable(); else a.enable(); }
        } catch (Throwable t) { ReflectCache.logOnce("act-bt", "toggleBluetooth err", t); }
    }

    static void toggleNfc(Context ctx) {
        try {
            NfcAdapter a = NfcAdapter.getDefaultAdapter(ctx);
            if (a != null) {
                boolean enabled = a.isEnabled();
                XposedHelpers.callMethod(a, enabled ? "disable" : "enable");
                toast(ctx, enabled ? "NFC: OFF" : "NFC: ON");
                return;
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-nfc", "toggleNfc err", t); }
        CustomTileTrigger.triggerExistingBuiltInTile("nfc");
    }

    static void toggleDnd(ClassLoader cl) {
        try {
            Object zmc = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ZEN_MODE_CTRL);
            if (zmc != null) {
                Object cur = XposedHelpers.callMethod(zmc, "getZen");
                XposedHelpers.callMethod(zmc, "setZen", ((cur instanceof Integer && (Integer) cur != 0) ? 0 : 1), null, ConfigStore.TAG);
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-dnd", "toggleDnd err", t); }
    }

    static void toggleAutoRotate(ClassLoader cl) {
        try {
            Object rlc = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_ROTATION_LOCK_CTRL);
            if (rlc != null) {
                XposedHelpers.callMethod(rlc, "setRotationLocked", !Boolean.TRUE.equals(XposedHelpers.callMethod(rlc, "isRotationLocked")));
            }
        } catch (Throwable t) { ReflectCache.logOnce("act-rot", "toggleAutoRotate err", t); }
    }

    static void openMediaPanel(Context ctx, ClassLoader cl) {
        try {
            Object f = getSysUiDependency(cl, ColorOs13Symbols.SYSUI_MEDIA_OUTPUT_DIALOG_FACTORY);
            if (f != null) { XposedHelpers.callMethod(f, "create", "", true, (Object) null); return; }
        } catch (Throwable t) { ReflectCache.logOnce("act-media", "openMediaPanel err", t); }
        showVolumePanel(ctx);
    }

    static void toast(Context ctx, String msg) {
        if (ctx == null || TextUtils.isEmpty(msg)) return;
        Context tCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        MAIN_HANDLER.post(() -> {
            try { Toast.makeText(tCtx, msg, Toast.LENGTH_SHORT).show(); }
            catch (RuntimeException e) { ReflectCache.logOnce("act-toast", "Toast err", e); }
        });
    }
}
