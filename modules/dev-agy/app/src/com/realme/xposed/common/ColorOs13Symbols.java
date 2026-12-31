package com.realme.xposed.common;

import android.content.pm.PackageManager;

/** Verified RMX3370_13.1.0.1100(EX01) framework, OEM, and R8 symbol targets. */
public final class ColorOs13Symbols {

    public static final int FLAG_RECEIVER_INCLUDE_BACKGROUND = 0x01000000;
    public static final int MATCH_GMS_QR_SCANNER_FLAGS =
            PackageManager.MATCH_DIRECT_BOOT_AWARE
                    | PackageManager.MATCH_DIRECT_BOOT_UNAWARE
                    | PackageManager.MATCH_DEFAULT_ONLY;

    // GSA
    public static final String PKG_GSA = "com.google.android.googlequicksearchbox";
    public static final String GSA_APP_PACKAGE_MANAGER = "android.app.ApplicationPackageManager";
    public static final String GSA_SEARCH_WIDGET_PROVIDER =
            "com.google.android.googlequicksearchbox.SearchWidgetProvider";
    public static final String FEATURE_CONTEXTUAL_SEARCH = "android.software.contextualsearch";
    public static final String FEATURE_GOOGLE_CONTEXTUAL_SEARCH =
            "com.google.android.feature.CONTEXTUAL_SEARCH";

    // SystemUI
    public static final String SYSUI_NAV_BAR_HELPER = "com.android.systemui.navigationbar.NavBarHelper";
    public static final String SYSUI_QUICK_STEP_CONTRACT = "com.android.systemui.shared.system.QuickStepContract";
    public static final String SYSUI_ASSIST_MANAGER = "com.android.systemui.assist.AssistManager";
    public static final String SYSUI_GLOBAL_ACTIONS_COMPONENT = "com.android.systemui.globalactions.GlobalActionsComponent";
    public static final String SYSUI_QS_TILE_HOST = "com.android.systemui.qs.QSTileHost";
    public static final String SYSUI_OPLUS_QS_FOOTER_CTRL = "com.oplusos.systemui.qs.OplusQSFooterViewController";
    public static final String SYSUI_OPLUS_QS_FOOTER_IMPL = "com.oplusos.systemui.qs.OplusQSFooterImpl";
    public static final String SYSUI_OPLUS_QS_GLOBAL_SEARCH_HELPER = "com.oplusos.systemui.qs.helper.OplusQSGlobalSearchHelper";
    public static final String SYSUI_QS_TILE_IMPL = "com.android.systemui.qs.tileimpl.QSTileImpl";
    public static final String SYSUI_GT_MODE_TILE_CLS = "com.oplus.performance.GTModeTile";
    public static final String SYSUI_GT_MODE_PKG = "com.oplus.battery";
    public static final String SYSUI_GT_MODE_RECEIVER_CLS = "com.oplus.performance.GTModeBroadcastReceiver";
    public static final String SYSUI_QR_SCANNER_CTRL = "com.android.systemui.qrcodescanner.controller.QRCodeScannerController";
    public static final String SYSUI_QR_SCANNER_TILE = "com.android.systemui.qs.tiles.QRCodeScannerTile";

    public static final String SYSUI_STATUS_BAR_WINDOW_CTRL = "com.android.systemui.statusbar.window.StatusBarWindowController";
    public static final String SYSUI_STATUS_BAR_WINDOW_STATE = "com.android.systemui.statusbar.window.StatusBarWindowController$State";
    public static final String SYSUI_NAVIGATION_BAR = "com.android.systemui.navigationbar.NavigationBar";
    public static final String SYSUI_OPLUS_NAV_BAR_VIEW = "com.oplusos.systemui.navigationbar.OplusNavigationBarView";
    public static final String SYSUI_ACTIVITY_MANAGER_WRAPPER = "com.android.systemui.shared.system.ActivityManagerWrapper";
    public static final String SYSUI_TASK_STACK_CHANGE_IMPL = "com.android.systemui.shared.system.TaskStackChangeListeners$Impl";
    public static final String SYSUI_COMMAND_QUEUE = "com.android.systemui.statusbar.CommandQueue";
    public static final String SYSUI_KEYGUARD_STATE_CTRL_IMPL = "com.android.systemui.statusbar.policy.KeyguardStateControllerImpl";
    public static final String SYSUI_NOTIF_SHADE_WINDOW_CTRL_IMPL = "com.android.systemui.statusbar.phone.NotificationShadeWindowControllerImpl";
    public static final String SYSUI_NOTIF_PANEL_VIEW_CTRL = "com.android.systemui.statusbar.phone.NotificationPanelViewController";
    public static final String SYSUI_PHONE_STATUS_BAR_VIEW = "com.android.systemui.statusbar.phone.PhoneStatusBarView";
    public static final String SYSUI_INPUT_MONITOR_COMPAT = "com.android.systemui.shared.system.InputMonitorCompat";
    public static final String SYSUI_INPUT_EVENT_LISTENER = "com.android.systemui.shared.system.InputChannelCompat$InputEventListener";

    public static final String SYSUI_DEPENDENCY = "com.android.systemui.Dependency";
    public static final String SYSUI_ACTIVITY_STARTER = "com.android.systemui.plugins.ActivityStarter";
    public static final String SYSUI_FLASHLIGHT_CTRL = "com.android.systemui.statusbar.policy.FlashlightController";
    public static final String SYSUI_BATTERY_CTRL = "com.android.systemui.statusbar.policy.BatteryController";
    public static final String SYSUI_BLUETOOTH_CTRL = "com.android.systemui.statusbar.policy.BluetoothController";
    public static final String SYSUI_ZEN_MODE_CTRL = "com.android.systemui.statusbar.policy.ZenModeController";
    public static final String SYSUI_ROTATION_LOCK_CTRL = "com.android.systemui.statusbar.policy.RotationLockController";
    public static final String SYSUI_MEDIA_OUTPUT_DIALOG_FACTORY = "com.android.systemui.media.dialog.MediaOutputDialogFactory";
    public static final String SYSUI_WALLET_ACTIVITY = "com.android.systemui.wallet.ui.WalletActivity";
    public static final String SYSUI_QUICK_ACCESS_WALLET_CLIENT = "android.service.quickaccesswallet.QuickAccessWalletClient";
    public static final String SYSUI_OPLUS_LONGSHOT_UTILS = "com.oplus.screenshot.OplusLongshotUtils";
    public static final String SYSUI_SERVICE_MANAGER = "android.os.ServiceManager";
    public static final String SYSUI_VIMS_STUB = "com.android.internal.app.IVoiceInteractionManagerService$Stub";

    // SystemUI Clocks
    public static final String SYSUI_BASE_CLOCK_EXT = "com.oplusos.systemui.ext.BaseClockExt";
    public static final String SYSUI_CLOCK = "com.android.systemui.statusbar.policy.Clock";
    public static final String SYSUI_RED_TEXT_CLOCK = "com.oplusos.systemui.keyguard.clock.RedTextClock";
    public static final String SYSUI_SINGLE_CLOCK_VIEW = "com.oplusos.systemui.keyguard.clock.SingleClockView";
    public static final String SYSUI_RED_SINGLE_CLOCK_VIEW = "com.oplusos.systemui.keyguard.clock.RedHorizontalSingleClockView";
    public static final String SYSUI_DUAL_CLOCK_VIEW = "com.oplusos.systemui.keyguard.clock.DualClockView";
    public static final String SYSUI_RED_DUAL_CLOCK_VIEW = "com.oplusos.systemui.keyguard.clock.RedHorizontalDualClockView";
    public static final String SYSUI_AOD_DEFAULT_CLOCK_VIEW = "com.oplusos.systemui.aod.aodclock.off.clock.DefaultClockView";
    public static final String[] SYSUI_AOD_STYLE_CLOCK_CLASSES = {
            "com.oplusos.systemui.aod.aodclock.widget.ClockStyleHorizontalOne",
            "com.oplusos.systemui.aod.aodclock.widget.ClockStyleHorizontalTwo",
            "com.oplusos.systemui.aod.aodclock.widget.ClockStyleVerticalOne"
    };

    // Settings (OTA Card EX01)
    public static final String SETTINGS_OTA_PREF_CLS = "com.oplus.settings.widget.preference.AboutDeviceOtaUpdatePreference";
    public static final String SETTINGS_OTA_CARD_VIEW_SUFFIX = "RelativeLayoutWithCard";
    public static final String SETTINGS_OTA_RES_LOGO_ANIM = "logo_view_os13";
    public static final String[] SETTINGS_OTA_RES_CONTENT_IDS = {
            "logo_view_os13", "oplus_version", "title_device_version", "update_btn"
    };
    public static final String[] SETTINGS_R8_OTA_REAPPLY_METHODS = {"Z", "c0", "d0", "e0"};
    public static final String SETTINGS_R8_OTA_ANIM_FIELD = "N";
    public static final String SETTINGS_R8_OTA_ANIM_STOP_METHOD = "i";
    public static final String[] SETTINGS_R8_OTA_CONTENT_FIELDS = {"N", "O", "P", "Q", "R"};

    // Launcher (OplusLauncher EX01)
    public static final String LAUNCHER_ASSISTANT_INPUT_CONSUMER = "com.android.quickstep.inputconsumers.AssistantInputConsumer";
    public static final String LAUNCHER_RECENTS_DEVICE_STATE = "com.android.quickstep.OplusBaseRecentsAnimationDeviceState";
    public static final String LAUNCHER_RECENTS_VIEW = "com.android.quickstep.views.RecentsView";
    public static final String LAUNCHER_RECENTS_ORIENTED_STATE = "com.android.quickstep.util.RecentsOrientedState";
    public static final String LAUNCHER_PAGED_ORIENTATION_HANDLER = "com.android.launcher3.touch.PagedOrientationHandler";
    public static final String LAUNCHER_STATE_MANAGER = "com.android.launcher3.statemanager.StateManager";
    public static final String LAUNCHER_BASE_STATE = "com.android.launcher3.statemanager.BaseState";
    public static final String LAUNCHER_STATE = "com.android.launcher3.LauncherState";
    public static final String LAUNCHER_ROTATION_HELPER = "com.android.launcher3.states.RotationHelper";
    public static final String LAUNCHER_ROTATION_HELPER_EXT_OPLUS = "com.android.launcher3.states.RotationHelperExtOplusImpl";
    public static final String LAUNCHER_INPUT_CONSUMER_PROXY = "com.android.quickstep.util.InputConsumerProxy";
    public static final String LAUNCHER_OVERVIEW_INPUT_CONSUMER = "com.android.quickstep.inputconsumers.OverviewInputConsumer";
    public static final String LAUNCHER_SIMPLE_ORIENT_TRANSFORMER = "com.android.quickstep.SimpleOrientationTouchTransformer";
    public static final String LAUNCHER_ORIENTATION_RECT_F = "com.android.quickstep.OrientationRectF";
    public static final String LAUNCHER_SYSTEM_UI_PROXY = "com.android.quickstep.SystemUiProxy";
    public static final String LAUNCHER_LAUNCHER3 = "com.android.launcher3.Launcher";
    public static final String LAUNCHER_VERSION_INFO = "com.android.common.config.VersionInfo";
    public static final String LAUNCHER_COMMON_UTILS = "com.android.launcher3.bottomsearch.CommonUtils";
    public static final String LAUNCHER_BOTTOM_CONTAINER = "com.android.launcher3.bottomsearch.BottomWidgetContainerView";
    public static final String LAUNCHER_BOTTOM_IMPL = "com.android.launcher3.bottomsearch.BottomSearchImpl";
    public static final String LAUNCHER_HOST_VIEW = "com.android.launcher3.widget.CustomLauncherAppWidgetHostView";
    public static final String LAUNCHER_BOTTOM_SEARCH_MGR = "com.android.launcher.bottomsearch.BottomSearchManager";
    public static final String LAUNCHER_WORKSPACE = "com.android.launcher3.Workspace";
    public static final String LAUNCHER_OPLUS_HOTSEAT = "com.android.launcher3.OplusHotseat";
    public static final String LAUNCHER_OPLUS_TEXT_CLOCK = "com.oplus.widget.OplusTextClock";

    // system_server (EX01)
    public static final String SERVER_PWM_EXT_IMPL = "com.android.server.policy.PhoneWindowManagerExtImpl";
    public static final String SERVER_DISPLAY_ROTATION = "com.android.server.wm.DisplayRotation";
    public static final String SERVER_DISPLAY_ROTATION_EXT_IMPL = "com.android.server.wm.DisplayRotationExtImpl";
    public static final String SERVER_ACTIVITY_RECORD = "com.android.server.wm.ActivityRecord";
    public static final String SERVER_TASK = "com.android.server.wm.Task";
    public static final String SERVER_OPLUS_SPLIT_SCREEN_SVC = "com.android.server.wm.OplusSplitScreenManagerService";
    public static final String SERVER_OPLUS_ZOOM_WIN_SVC = "com.android.server.wm.OplusZoomWindowManagerService";
    public static final String SERVER_OPLUS_ZOOM_WIN_CFG = "com.android.server.wm.OplusZoomWindowConfig";
    public static final String SERVER_OPLUS_ZOOM_RUS_MGR = "com.android.server.wm.OplusZoomWindowRUSConfigManager";
    public static final String SERVER_OPLUS_ZOOM_RUS_CFG = "com.oplus.zoomwindow.OplusZoomWindowRUSConfig";

    private ColorOs13Symbols() {}
}
