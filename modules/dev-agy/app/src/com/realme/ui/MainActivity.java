package com.realme.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.realme.R;
import com.realme.config.ActionCatalog;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import com.realme.config.OtaBgProvider;

/** Minimalist Material You single-page configuration UI for com.realme. */
public final class MainActivity extends Activity {

    private static final int REQ_PICK_OTA_BG = 4102;
    private static final String LAUNCHER_ALIAS_SUFFIX = ".MainActivityLauncher";

    private interface BoolConsumer { void accept(boolean v); }
    private interface StrSupplier { String get(); }
    private interface StrConsumer { void accept(String v); }

    private ConfigData mConfig = new ConfigData();
    private boolean mBindingUi, mSkipNextResumeReload;
    private int mLabelGen;
    private Dialog mActiveDialog;

    private Switch mSwCornerLeft, mSwCornerRight, mSwPowerLong, mSwQsSearch, mSwDockSearchLong;
    private TextView mSubCornerLeft, mSubCornerRight, mSubPowerLong, mSubQsSearch, mSubDockSearchLong;
    private Switch mSwMultiAudio, mSwGtLongPress, mSwMultiFloat, mSwForceAllMultiWindow;
    private Switch mSwHideStatus, mSwHideNav, mSwRedFirstClockDigit, mSwOtaCardBg;
    private Switch mSwCollapsePageIndicator, mSwCollapseTopGap, mSwRotationSuggestion180, mSwHideLauncherIcon;
    private TextView mSubPerApp;

    public static boolean isLauncherIconHidden(Context ctx) {
        try {
            ComponentName alias = new ComponentName(ctx.getPackageName(), ctx.getPackageName() + LAUNCHER_ALIAS_SUFFIX);
            return ctx.getPackageManager().getComponentEnabledSetting(alias) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        } catch (RuntimeException e) {
            Log.w(ConfigStore.TAG, "Launcher alias query failed", e);
            return true;
        }
    }

    public static boolean setLauncherIconHidden(Context ctx, boolean hidden) {
        try {
            ComponentName alias = new ComponentName(ctx.getPackageName(), ctx.getPackageName() + LAUNCHER_ALIAS_SUFFIX);
            int state = hidden ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED : PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
            ctx.getPackageManager().setComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP);
            return true;
        } catch (RuntimeException e) {
            Log.w(ConfigStore.TAG, "Launcher alias update failed", e);
            return false;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setDecorFitsSystemWindows(false);
        mConfig = ConfigStore.loadLocal(this);
        buildContentView();
        bindConfigToUi();
        mSkipNextResumeReload = true;
        ActionPickerSheet.preloadAsync(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mSkipNextResumeReload) { mSkipNextResumeReload = false; return; }
        mConfig = ConfigStore.loadLocal(this);
        bindConfigToUi();
    }

    @Override
    protected void onDestroy() {
        if (mActiveDialog != null && mActiveDialog.isShowing()) mActiveDialog.dismiss();
        mActiveDialog = null;
        super.onDestroy();
    }

    private void trackDialog(Dialog dlg) {
        if (mActiveDialog != null && mActiveDialog != dlg && mActiveDialog.isShowing()) mActiveDialog.dismiss();
        mActiveDialog = dlg;
    }

    private void buildContentView() {
        int dp1 = BottomSheetScaffold.dp(this, 1);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(getColor(R.color.md_bg));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp1 * 20, dp1 * 14, dp1 * 16, dp1 * 10);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(R.string.app_name);
        tvTitle.setTextColor(getColor(R.color.md_on_surface));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnRestore = BottomSheetScaffold.makePillButton(
                this, getString(R.string.btn_restore), R.color.md_danger_container, R.color.md_danger, 13, 99, 14, 8);
        btnRestore.setOnClickListener(v -> confirmFullRestore());
        topBar.addView(btnRestore);
        page.addView(topBar);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp1 * 16, dp1 * 4, dp1 * 16, dp1 * 28);
        scroll.addView(content);

        buildGestureSection(content);
        buildSystemSection(content);
        buildDisplaySection(content);

        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            topBar.setPadding(dp1 * 20, bars.top + dp1 * 12, dp1 * 16, dp1 * 10);
            content.setPadding(dp1 * 16, dp1 * 4, dp1 * 16, bars.bottom + dp1 * 28);
            return insets;
        });
        setContentView(page);
    }

    private void buildGestureSection(LinearLayout content) {
        content.addView(BottomSheetScaffold.makeSectionHeader(this, getString(R.string.sec_gestures)));
        LinearLayout card = BottomSheetScaffold.makeCard(this);
        BottomSheetScaffold.RowHolder rL = addActionRow(card, R.string.feat_corner_left, true,
                () -> mConfig.cornerLeftAction, s -> mConfig.cornerLeftAction = s, v -> mConfig.cornerLeftEnabled = v);
        mSwCornerLeft = rL.sw; mSubCornerLeft = rL.sub;
        BottomSheetScaffold.RowHolder rR = addActionRow(card, R.string.feat_corner_right, true,
                () -> mConfig.cornerRightAction, s -> mConfig.cornerRightAction = s, v -> mConfig.cornerRightEnabled = v);
        mSwCornerRight = rR.sw; mSubCornerRight = rR.sub;
        BottomSheetScaffold.RowHolder rP = addActionRow(card, R.string.feat_power_long, true,
                () -> mConfig.powerLongPressAction, s -> mConfig.powerLongPressAction = s, v -> mConfig.powerLongPressEnabled = v);
        mSwPowerLong = rP.sw; mSubPowerLong = rP.sub;
        BottomSheetScaffold.RowHolder rQ = addActionRow(card, R.string.feat_qs_search, true,
                () -> mConfig.qsSearchAction, s -> mConfig.qsSearchAction = s, v -> mConfig.qsSearchEnabled = v);
        mSwQsSearch = rQ.sw; mSubQsSearch = rQ.sub;
        BottomSheetScaffold.RowHolder rD = addActionRow(card, R.string.feat_dock_search_long, false,
                () -> mConfig.dockSearchLongPressAction, s -> mConfig.dockSearchLongPressAction = s, v -> mConfig.dockSearchLongPressEnabled = v);
        mSwDockSearchLong = rD.sw; mSubDockSearchLong = rD.sub;
        content.addView(card);
    }

    private void buildSystemSection(LinearLayout content) {
        content.addView(BottomSheetScaffold.makeSectionHeader(this, getString(R.string.sec_system)));
        LinearLayout card = BottomSheetScaffold.makeCard(this);
        mSwMultiAudio = addToggle(card, R.string.feat_multi_audio, true, v -> mConfig.multiAppAudioEnabled = v);
        mSwGtLongPress = addToggle(card, R.string.feat_gt_long_press, true, v -> mConfig.gtLongPressBatterySaver = v);
        mSwMultiFloat = addToggle(card, R.string.feat_multi_float, true, v -> mConfig.unlimitedFloatingWindows = v);
        mSwForceAllMultiWindow = addToggle(card, R.string.feat_force_all_multiwindow, false, v -> mConfig.forceAllAppsMultiWindow = v);
        content.addView(card);
    }

    private void buildDisplaySection(LinearLayout content) {
        content.addView(BottomSheetScaffold.makeSectionHeader(this, getString(R.string.sec_display)));
        LinearLayout card = BottomSheetScaffold.makeCard(this);
        mSwHideStatus = addToggle(card, R.string.feat_hide_status, true, v -> mConfig.hideStatusBar = v);
        mSwHideNav = addToggle(card, R.string.feat_hide_nav, true, v -> mConfig.hideNavBar = v);

        BottomSheetScaffold.RowHolder rPerApp = BottomSheetScaffold.addNavRow(this, card, getString(R.string.feat_per_app), true);
        mSubPerApp = rPerApp.sub;
        rPerApp.row.setOnClickListener(v -> trackDialog(PerAppBlacklistSheet.show(
                this, mConfig.getEffectiveAppBarModes(), mConfig.hideStatusBar, mConfig.hideNavBar, updated -> {
                    mConfig.setAppBarModes(updated);
                    commitConfig(true);
                })));
        card.addView(BottomSheetScaffold.makeDivider(this, 0));

        mSwRedFirstClockDigit = addToggle(card, R.string.feat_red_first_clock_digit, true, v -> mConfig.redFirstClockDigit = v);

        BottomSheetScaffold.RowHolder rOta = BottomSheetScaffold.addSwitchRow(this, card, getString(R.string.feat_ota_card_bg), true, true);
        mSwOtaCardBg = rOta.sw;
        rOta.sub.setText("984x372");
        mSwOtaCardBg.setOnCheckedChangeListener((b, checked) -> {
            if (mBindingUi) return;
            mConfig.otaCardBgEnabled = checked;
            commitConfig(false);
            if (checked && !OtaBgProvider.getImageFile(this).isFile()) openOtaCardBgSheet();
        });
        rOta.textArea.setOnClickListener(v -> openOtaCardBgSheet());

        mSwCollapsePageIndicator = addToggle(card, R.string.feat_collapse_page_indicator, true, v -> mConfig.collapsePageIndicatorGap = v);
        mSwCollapseTopGap = addToggle(card, R.string.feat_collapse_top_gap, true, v -> mConfig.collapseTopStatusGap = v);

        BottomSheetScaffold.addNavRow(this, card, getString(R.string.feat_dock_search_geom), false).row
                .setOnClickListener(v -> trackDialog(DockSearchGeomSheet.show(
                        this, mConfig.dockSearchWidthPx, mConfig.dockSearchBottomMarginPx, mConfig.dockSearchScalePercent,
                        (w, b, s) -> {
                            mConfig.dockSearchWidthPx = w;
                            mConfig.dockSearchBottomMarginPx = b;
                            mConfig.dockSearchScalePercent = s;
                            commitConfig(false);
                        })));
        card.addView(BottomSheetScaffold.makeDivider(this, 0));

        mSwRotationSuggestion180 = addToggle(card, R.string.feat_rotation_suggestion_180, true, v -> mConfig.rotationSuggestion180 = v);
        BottomSheetScaffold.addNavRow(this, card, getString(R.string.feat_per_app_rotation), false).row
                .setOnClickListener(v -> trackDialog(PerAppRotationSheet.show(
                        this, mConfig.getEffectiveAppRotationModes(), updated -> {
                            mConfig.setAppRotationModes(updated);
                            commitConfig(false);
                        })));
        card.addView(BottomSheetScaffold.makeDivider(this, 0));

        mSwHideLauncherIcon = BottomSheetScaffold.addSwitchRow(this, card, getString(R.string.feat_hide_launcher_icon), false, false).sw;
        mSwHideLauncherIcon.setOnCheckedChangeListener((b, checked) -> {
            if (mBindingUi) return;
            Context appCtx = getApplicationContext();
            if (!setLauncherIconHidden(this, checked)) {
                bindConfigToUi();
                Toast.makeText(appCtx, "Cannot update Launcher icon state", Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(appCtx, checked ? "Hidden from Launcher — open via Vector" : "Launcher icon restored", Toast.LENGTH_SHORT).show();
        });
        content.addView(card);
    }

    private void bindConfigToUi() {
        mBindingUi = true;
        try {
            mSwCornerLeft.setChecked(mConfig.cornerLeftEnabled);
            mSwCornerRight.setChecked(mConfig.cornerRightEnabled);
            mSwPowerLong.setChecked(mConfig.powerLongPressEnabled);
            mSwQsSearch.setChecked(mConfig.qsSearchEnabled);
            mSwDockSearchLong.setChecked(mConfig.dockSearchLongPressEnabled);
            mSwMultiAudio.setChecked(mConfig.multiAppAudioEnabled);
            mSwGtLongPress.setChecked(mConfig.gtLongPressBatterySaver);
            mSwMultiFloat.setChecked(mConfig.unlimitedFloatingWindows);
            mSwForceAllMultiWindow.setChecked(mConfig.forceAllAppsMultiWindow);
            mSwHideStatus.setChecked(mConfig.hideStatusBar);
            mSwHideNav.setChecked(mConfig.hideNavBar);
            int custom = mConfig.getCustomizedAppCount();
            mSubPerApp.setText(custom == 0 ? "Default" : (custom + " customized"));
            mSwRedFirstClockDigit.setChecked(mConfig.redFirstClockDigit);
            mSwOtaCardBg.setChecked(mConfig.otaCardBgEnabled);
            mSwCollapsePageIndicator.setChecked(mConfig.collapsePageIndicatorGap);
            mSwCollapseTopGap.setChecked(mConfig.collapseTopStatusGap);
            mSwRotationSuggestion180.setChecked(mConfig.rotationSuggestion180);
            mSwHideLauncherIcon.setChecked(isLauncherIconHidden(this));
        } finally { mBindingUi = false; }

        resolveActionLabelsAsync(
                new String[]{mConfig.cornerLeftAction, mConfig.cornerRightAction, mConfig.powerLongPressAction,
                        mConfig.qsSearchAction, mConfig.dockSearchLongPressAction},
                new TextView[]{mSubCornerLeft, mSubCornerRight, mSubPowerLong, mSubQsSearch, mSubDockSearchLong});
    }

    private void resolveActionLabelsAsync(String[] specs, TextView[] views) {
        boolean needsAsync = false;
        for (int i = 0; i < specs.length; i++) {
            String builtin = ActionCatalog.findBuiltinLabel(specs[i]);
            if (builtin != null) views[i].setText(builtin);
            else needsAsync = true;
        }
        if (!needsAsync) return;
        int gen = ++mLabelGen;
        Context appCtx = getApplicationContext();
        BottomSheetScaffold.scan().execute(() -> {
            String[] resolved = new String[specs.length];
            for (int i = 0; i < specs.length; i++) resolved[i] = ActionCatalog.resolveActionLabel(appCtx, specs[i]);
            BottomSheetScaffold.postMain(() -> {
                if (!BottomSheetScaffold.isActivityAlive(this) || gen != mLabelGen) return;
                for (int i = 0; i < views.length; i++) views[i].setText(resolved[i]);
            });
        });
    }

    private void commitConfig(boolean refreshLabels) {
        String json = mConfig.copy().toJsonString();
        Context appCtx = getApplicationContext();
        BottomSheetScaffold.io().execute(() -> ConfigStore.saveAndNotify(appCtx, json, false));
        if (refreshLabels) bindConfigToUi();
    }

    private void openOtaCardBgSheet() {
        trackDialog(OtaCardBgSheet.show(this, mConfig.otaCardBgEnabled, mConfig.otaCardHideText, mConfig.otaCardBgVersion,
                new OtaCardBgSheet.Callback() {
                    @Override
                    public void onStateChanged(boolean enabled, boolean hideText, long version) {
                        mConfig.otaCardBgEnabled = enabled;
                        mConfig.otaCardHideText = hideText;
                        mConfig.otaCardBgVersion = version;
                        mBindingUi = true;
                        try { mSwOtaCardBg.setChecked(enabled); } finally { mBindingUi = false; }
                        commitConfig(false);
                    }
                    @Override public void onPickImageRequested() { launchOtaBgPicker(); }
                }));
    }

    private void launchOtaBgPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try { startActivityForResult(intent, REQ_PICK_OTA_BG); }
        catch (ActivityNotFoundException ignored) {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_PICK_OTA_BG); }
            catch (ActivityNotFoundException e) { Toast.makeText(getApplicationContext(), "No image picker available", Toast.LENGTH_SHORT).show(); }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK_OTA_BG || res != RESULT_OK || data == null || data.getData() == null) return;
        Context appCtx = getApplicationContext();
        OtaCardBgSheet.importImageAsync(this, data.getData(), () -> {
            if (isFinishing() || isDestroyed()) return;
            mConfig.otaCardBgEnabled = true;
            mConfig.otaCardBgVersion = System.currentTimeMillis();
            commitConfig(true);
            Toast.makeText(appCtx, "OTA card image saved", Toast.LENGTH_SHORT).show();
            openOtaCardBgSheet();
        }, () -> {
            if (!isFinishing() && !isDestroyed()) Toast.makeText(appCtx, "Cannot read selected image", Toast.LENGTH_SHORT).show();
        });
    }

    private void confirmFullRestore() {
        Context appCtx = getApplicationContext();
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.restore_title)
                .setMessage(R.string.restore_msg)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_confirm, (d, w) -> BottomSheetScaffold.io().execute(() -> {
                    OtaBgProvider.getImageFile(appCtx).delete();
                    OtaCardBgSheet.clearPreviewCache();
                    setLauncherIconHidden(appCtx, true);
                    ConfigStore.saveAndNotify(appCtx, new ConfigData().toJsonString(), true);
                    BottomSheetScaffold.postMain(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        mConfig = new ConfigData();
                        bindConfigToUi();
                        Toast.makeText(appCtx, "Xposed settings reset.", Toast.LENGTH_LONG).show();
                    });
                }))
                .create();
        trackDialog(dlg);
        dlg.show();
    }

    private BottomSheetScaffold.RowHolder addActionRow(
            LinearLayout card, int titleRes, boolean divider,
            StrSupplier getSpec, StrConsumer setSpec, BoolConsumer onToggle) {
        String title = getString(titleRes);
        BottomSheetScaffold.RowHolder h = BottomSheetScaffold.addSwitchRow(this, card, title, true, divider);
        h.textArea.setOnClickListener(v -> trackDialog(ActionPickerSheet.show(this, title, getSpec.get(), spec -> {
            setSpec.accept(spec);
            commitConfig(true);
        })));
        h.sw.setOnCheckedChangeListener((b, checked) -> { if (!mBindingUi) { onToggle.accept(checked); commitConfig(false); } });
        return h;
    }

    private Switch addToggle(LinearLayout card, int titleRes, boolean divider, BoolConsumer onToggle) {
        Switch sw = BottomSheetScaffold.addSwitchRow(this, card, getString(titleRes), false, divider).sw;
        sw.setOnCheckedChangeListener((b, checked) -> { if (!mBindingUi) { onToggle.accept(checked); commitConfig(false); } });
        return sw;
    }
}
