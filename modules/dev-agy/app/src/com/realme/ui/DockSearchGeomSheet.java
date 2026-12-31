package com.realme.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import com.realme.R;
import com.realme.config.ConfigData;

/** BottomSheet for tuning Google Dock Search vertical offset (px), width (px), and scale (%). */
public final class DockSearchGeomSheet {

    public interface Callback { void onGeometryChanged(int widthPx, int bottomMarginPx, int scalePercent); }
    private interface IntConsumer { void accept(int value); }

    private static final class MetricControl {
        final EditText input; final SeekBar seek; final int sliderMin, sliderMax;
        MetricControl(EditText i, SeekBar s, int min, int max) { input = i; seek = s; sliderMin = min; sliderMax = max; }

        void setValue(int val, boolean[] prog) {
            prog[0] = true;
            try {
                input.setText(String.valueOf(val));
                input.setSelection(input.getText().length());
                seek.setProgress(Math.max(0, Math.min(sliderMax - sliderMin, val - sliderMin)));
            } finally { prog[0] = false; }
        }

        int readClamped(int min, int max, int fallback) {
            try {
                String t = input.getText().toString().trim();
                return t.isEmpty() ? fallback : Math.max(min, Math.min(max, Integer.parseInt(t)));
            } catch (NumberFormatException ignored) { return fallback; }
        }
    }

    private DockSearchGeomSheet() {}

    public static Dialog show(Context ctx, int initW, int initB, int initS, Callback cb) {
        BottomSheetScaffold.SheetParts sheet = BottomSheetScaffold.create(
                ctx, ctx.getString(R.string.feat_dock_search_geom), 18, 24, 14, 12);
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int screenW = Math.min(dm.widthPixels, dm.heightPixels);
        int defW = Math.max(400, screenW - Math.round(32f * dm.density));
        int defB = Math.max(1, Math.round(51f * (dm.density / 3f) * 0.55f));

        int[] w = {initW}, b = {initB}, s = {ConfigData.clampDockSearchScale(initS)};
        boolean[] wAuto = {initW <= 0}, bAuto = {initB < 0}, prog = {false};

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        sheet.root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Runnable[] pending = {null};
        Runnable notifyNow = () -> {
            if (pending[0] != null) { BottomSheetScaffold.removeMain(pending[0]); pending[0] = null; }
            if (cb != null && BottomSheetScaffold.isActivityAlive(ctx)) cb.onGeometryChanged(w[0], b[0], s[0]);
        };
        Runnable notifyDebounced = () -> {
            if (pending[0] != null) BottomSheetScaffold.removeMain(pending[0]);
            pending[0] = () -> { pending[0] = null; if (cb != null && BottomSheetScaffold.isActivityAlive(ctx)) cb.onGeometryChanged(w[0], b[0], s[0]); };
            BottomSheetScaffold.postMainDelayed(pending[0], 180L);
        };

        MetricControl bCtrl = addMetricRow(ctx, body, "Vertical", "px", 0, 0, 300, 600, 2,
                bAuto[0] ? defB : b[0], prog,
                v -> { bAuto[0] = false; b[0] = v; notifyNow.run(); },
                v -> { bAuto[0] = false; b[0] = v; notifyDebounced.run(); });
        MetricControl wCtrl = addMetricRow(ctx, body, "Width", "px", 400, 500, screenW, screenW, 4,
                wAuto[0] ? defW : w[0], prog,
                v -> { wAuto[0] = false; w[0] = v; notifyNow.run(); },
                v -> { wAuto[0] = false; w[0] = v; notifyDebounced.run(); });
        MetricControl sCtrl = addMetricRow(ctx, body, "Scale", "%", 70, 70, 140, 140, 1, s[0], prog,
                v -> { s[0] = ConfigData.clampDockSearchScale(v); notifyNow.run(); },
                v -> { s[0] = ConfigData.clampDockSearchScale(v); notifyDebounced.run(); });

        LinearLayout btnRow = new LinearLayout(ctx);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp1 * 12;
        TextView btnReset = BottomSheetScaffold.makePillButton(ctx, "Default", R.color.md_secondary_container, R.color.md_on_secondary_container, 14, 16, 14, 12);
        TextView btnDone = BottomSheetScaffold.makePillButton(ctx, "Apply", R.color.md_primary_container, R.color.md_on_primary_container, 14, 16, 14, 12);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rLp.rightMargin = dp1 * 10;
        btnRow.addView(btnReset, rLp);
        btnRow.addView(btnDone, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(btnRow, brLp);

        btnReset.setOnClickListener(v -> {
            wAuto[0] = true; bAuto[0] = true; w[0] = -1; b[0] = -1; s[0] = 100;
            bCtrl.setValue(defB, prog); wCtrl.setValue(defW, prog); sCtrl.setValue(100, prog);
            notifyNow.run();
        });
        btnDone.setOnClickListener(v -> {
            b[0] = bAuto[0] ? -1 : bCtrl.readClamped(0, 600, b[0]);
            w[0] = wAuto[0] ? -1 : wCtrl.readClamped(400, screenW, w[0]);
            s[0] = ConfigData.clampDockSearchScale(sCtrl.readClamped(70, 140, s[0]));
            notifyNow.run();
            sheet.dialog.dismiss();
        });
        sheet.dialog.setOnDismissListener(d -> { if (pending[0] != null) notifyNow.run(); });
        return BottomSheetScaffold.attachAndShow(sheet, true);
    }

    private static MetricControl addMetricRow(
            Context ctx, LinearLayout parent, String label, String unit,
            int hardMin, int sMin, int sMax, int hardMax, int step, int initVal,
            boolean[] prog, IntConsumer onCommit, IntConsumer onDebounced) {
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        BottomSheetScaffold.styleRoundedBg(ctx, box, 16, R.color.md_surface_variant);
        box.setPadding(dp1 * 14, dp1 * 12, dp1 * 14, dp1 * 12);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.bottomMargin = dp1 * 10;
        parent.addView(box, boxLp);

        LinearLayout top = new LinearLayout(ctx);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvLbl = new TextView(ctx);
        tvLbl.setText(label); tvLbl.setTextColor(ctx.getColor(R.color.md_on_surface));
        tvLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f); tvLbl.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(tvLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnMinus = makeStepBtn(ctx, "−");
        top.addView(btnMinus);

        EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setSingleLine(true); input.setGravity(Gravity.CENTER);
        input.setTextColor(ctx.getColor(R.color.md_on_surface));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f); input.setTypeface(Typeface.DEFAULT_BOLD);
        BottomSheetScaffold.styleRoundedBg(ctx, input, 10, R.color.md_surface);
        input.setPadding(dp1 * 8, dp1 * 5, dp1 * 8, dp1 * 5);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(dp1 * 64, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.leftMargin = dp1 * 6; inLp.rightMargin = dp1 * 4;
        top.addView(input, inLp);

        TextView tvUnit = new TextView(ctx);
        tvUnit.setText(unit); tvUnit.setTextColor(ctx.getColor(R.color.md_on_surface_variant));
        tvUnit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uLp.rightMargin = dp1 * 6;
        top.addView(tvUnit, uLp);

        TextView btnPlus = makeStepBtn(ctx, "+");
        top.addView(btnPlus);
        box.addView(top);

        SeekBar seek = new SeekBar(ctx);
        seek.setMax(Math.max(1, sMax - sMin));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp1 * 8;
        box.addView(seek, sLp);

        MetricControl ctrl = new MetricControl(input, seek, sMin, sMax);
        ctrl.setValue(initVal, prog);

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (prog[0] || !fromUser) return;
                prog[0] = true;
                try { input.setText(String.valueOf(sMin + p)); input.setSelection(input.getText().length()); }
                finally { prog[0] = false; }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) { onCommit.accept(sMin + sb.getProgress()); }
        });

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (prog[0]) return;
                String t = s.toString().trim();
                if (t.isEmpty()) return;
                try {
                    int val = Math.max(hardMin, Math.min(hardMax, Integer.parseInt(t)));
                    prog[0] = true;
                    try { seek.setProgress(Math.max(0, Math.min(sMax - sMin, val - sMin))); } finally { prog[0] = false; }
                    onDebounced.accept(val);
                } catch (NumberFormatException ignored) {}
            }
        });
        input.setOnEditorActionListener((v, actId, ev) -> {
            if (actId == EditorInfo.IME_ACTION_DONE) {
                int val = ctrl.readClamped(hardMin, hardMax, initVal);
                ctrl.setValue(val, prog);
                onCommit.accept(val);
            }
            return false;
        });
        btnMinus.setOnClickListener(v -> { int n = Math.max(hardMin, ctrl.readClamped(hardMin, hardMax, initVal) - step); ctrl.setValue(n, prog); onCommit.accept(n); });
        btnPlus.setOnClickListener(v -> { int n = Math.min(hardMax, ctrl.readClamped(hardMin, hardMax, initVal) + step); ctrl.setValue(n, prog); onCommit.accept(n); });
        return ctrl;
    }

    private static TextView makeStepBtn(Context ctx, String sym) {
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        TextView tv = new TextView(ctx);
        tv.setText(sym); tv.setTextColor(ctx.getColor(R.color.md_on_secondary_container));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16); tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        BottomSheetScaffold.styleRoundedBg(ctx, tv, 10, R.color.md_secondary_container);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp1 * 32, dp1 * 32));
        return tv;
    }
}
