package com.realme.xposed;

import android.content.Context;
import com.realme.config.ActionSpec;
import com.realme.xposed.common.ReflectCache;

/** Typed action dispatcher executing validated ActionSpecs inside SystemUI. */
public final class ActionExecutor {

    private ActionExecutor() {}

    public static void setGlobalActionsComponent(Object c) { SystemQuickActions.setGlobalActionsComponent(c); }
    public static void setQsTileHost(Object host) { CustomTileTrigger.setQsTileHost(host); }
    static void wakeScreenIfNeeded(Context ctx) { SystemQuickActions.wakeScreenIfNeeded(ctx); }

    public static void execute(Context ctx, ClassLoader cl, String spec, Object assistManager) {
        dispatch(ctx, cl, spec, assistManager, false);
    }

    public static void executeFromQs(Context ctx, ClassLoader cl, String spec) {
        dispatch(ctx, cl, spec, null, true);
    }

    public static void toggleBatterySaver(Context ctx, ClassLoader cl) {
        SystemQuickActions.MAIN_HANDLER.post(() -> SystemQuickActions.toggleBatterySaver(ctx, cl));
    }

    private static void dispatch(Context ctx, ClassLoader cl, String raw, Object assistManager, boolean fromQs) {
        ActionSpec spec = ActionSpec.parse(raw);
        if (ctx == null || spec == null || spec.type == ActionSpec.Type.NONE) return;
        SystemQuickActions.MAIN_HANDLER.post(() -> {
            try {
                if (needsScreenWake(spec)) SystemQuickActions.wakeScreenIfNeeded(ctx);
                switch (spec.type) {
                    case APP: AppShortcutLauncher.launchPackage(ctx, cl, spec.pkg); break;
                    case SHORTCUT: AppShortcutLauncher.launchShortcut(ctx, cl, spec.pkg, spec.target); break;
                    case TILE: CustomTileTrigger.triggerCustomTile(ctx, spec.pkg, spec.target); break;
                    case BUILTIN: executeBuiltin(ctx, cl, spec.raw, assistManager, fromQs); break;
                    default: break;
                }
            } catch (RuntimeException e) {
                ReflectCache.logOnce("act-exec:" + spec.raw, "ActionExecutor err (" + spec.raw + ")", e);
            }
        });
    }

    private static void executeBuiltin(Context ctx, ClassLoader cl, String id, Object assistManager, boolean fromQs) {
        switch (id) {
            case ActionSpec.ACTION_GEMINI_FLOAT:
                SystemAssistActions.launchGeminiFloat(ctx, cl, assistManager, null, false);
                return;
            case ActionSpec.ACTION_CIRCLE_TO_SEARCH:
                if (fromQs) {
                    SystemQuickActions.collapsePanels(cl);
                    SystemQuickActions.MAIN_HANDLER.postDelayed(
                            () -> SystemAssistActions.launchCircleToSearch(ctx, cl, assistManager), 220L);
                } else {
                    SystemAssistActions.launchCircleToSearch(ctx, cl, assistManager);
                }
                return;
            case ActionSpec.ACTION_WALLET_POPUP: SystemAssistActions.launchWalletPopup(ctx, cl); return;
            case ActionSpec.ACTION_GMS_QR_SCANNER: SystemAssistActions.launchGmsQrScanner(ctx, cl); return;
            case ActionSpec.ACTION_QS_POWER_MENU:
                if (fromQs) SystemQuickActions.collapsePanels(cl);
                SystemQuickActions.showPowerMenu();
                return;
            case ActionSpec.ACTION_QS_WIFI: SystemQuickActions.toggleWifi(ctx); return;
            case ActionSpec.ACTION_QS_VOLUME: SystemQuickActions.showVolumePanel(ctx); return;
            case ActionSpec.ACTION_QS_FLASHLIGHT: SystemQuickActions.toggleFlashlight(cl); return;
            case ActionSpec.ACTION_QS_SCREENSHOT: SystemQuickActions.takeScreenshot(ctx, cl); return;
            case ActionSpec.ACTION_QS_LOCK_SCREEN:
                if (fromQs) SystemQuickActions.collapsePanels(cl);
                SystemQuickActions.lockScreen(ctx);
                return;
            case ActionSpec.ACTION_QS_EXPAND_PANEL: SystemQuickActions.expandSettingsPanel(cl); return;
            case ActionSpec.ACTION_QS_BATTERY_SAVER: SystemQuickActions.toggleBatterySaver(ctx, cl); return;
            case ActionSpec.ACTION_QS_GT_MODE: SystemQuickActions.toggleGtMode(ctx); return;
            case ActionSpec.ACTION_QS_BLUETOOTH: SystemQuickActions.toggleBluetooth(cl); return;
            case ActionSpec.ACTION_QS_NFC: SystemQuickActions.toggleNfc(ctx); return;
            case ActionSpec.ACTION_QS_DND: SystemQuickActions.toggleDnd(cl); return;
            case ActionSpec.ACTION_QS_AUTO_ROTATE: SystemQuickActions.toggleAutoRotate(cl); return;
            case ActionSpec.ACTION_QS_MEDIA: SystemQuickActions.openMediaPanel(ctx, cl); return;
            default: ReflectCache.logOnce("act-unknown:" + id, "Unknown builtin: " + id, null);
        }
    }

    private static boolean needsScreenWake(ActionSpec spec) {
        if (spec.type == ActionSpec.Type.APP || spec.type == ActionSpec.Type.SHORTCUT) return true;
        if (spec.type != ActionSpec.Type.BUILTIN) return false;
        switch (spec.raw) {
            case ActionSpec.ACTION_GEMINI_FLOAT:
            case ActionSpec.ACTION_CIRCLE_TO_SEARCH:
            case ActionSpec.ACTION_WALLET_POPUP:
            case ActionSpec.ACTION_GMS_QR_SCANNER:
            case ActionSpec.ACTION_QS_POWER_MENU:
            case ActionSpec.ACTION_QS_VOLUME:
            case ActionSpec.ACTION_QS_EXPAND_PANEL:
            case ActionSpec.ACTION_QS_MEDIA:
                return true;
            default:
                return false;
        }
    }
}
