package com.realme.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import com.realme.R;
import com.realme.config.RotationPolicy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Per-app & Home Launcher Rotation Override BottomSheet. */
public final class PerAppRotationSheet {

    public interface OnChanged { void onChanged(Map<String, Integer> appRotationModes); }

    private PerAppRotationSheet() {}

    public static Dialog show(Context ctx, Map<String, Integer> currentModes, OnChanged cb) {
        BottomSheetScaffold.SheetParts sheet = BottomSheetScaffold.create(ctx, ctx.getString(R.string.feat_per_app_rotation), 17, 30, 12, 10);
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        Map<String, Integer> working = RotationPolicy.normalizeModes(currentModes);

        EditText search = BottomSheetScaffold.addSearchBox(ctx, sheet.root, 10, 8);
        LinearLayout filterRow = new LinearLayout(ctx);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = dp1 * 8;

        TextView btnAll = BottomSheetScaffold.makeFilterPill(ctx, "All");
        TextView btnCustom = BottomSheetScaffold.makeFilterPill(ctx, "Customized (" + working.size() + ")");
        TextView btnClear = BottomSheetScaffold.makeFilterPill(ctx, "Clear");
        LinearLayout.LayoutParams f1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        f1.rightMargin = dp1 * 8;
        filterRow.addView(btnAll, f1);
        filterRow.addView(btnCustom);
        filterRow.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
        filterRow.addView(btnClear);
        sheet.root.addView(filterRow, flp);

        int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.54f);
        ListView listView = BottomSheetScaffold.addMaxHeightListView(ctx, sheet.root, maxH, 4);

        List<InstalledAppsLoader.AppEntry> allApps = new ArrayList<>(), filtered = new ArrayList<>();
        boolean[] onlyCustom = {false};

        Runnable refreshPills = () -> {
            btnCustom.setText("Customized (" + working.size() + ")");
            BottomSheetScaffold.styleFilterPill(ctx, btnAll, !onlyCustom[0]);
            BottomSheetScaffold.styleFilterPill(ctx, btnCustom, onlyCustom[0]);
            BottomSheetScaffold.styleChip(ctx, btnClear, 99, R.color.md_danger_container, R.color.md_danger, 0, true);
            btnClear.setVisibility(working.isEmpty() ? View.GONE : View.VISIBLE);
        };
        refreshPills.run();

        BaseAdapter[] adapterRef = new BaseAdapter[1];
        Runnable applyFilter = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filtered.clear();
            for (InstalledAppsLoader.AppEntry e : allApps) {
                if ((!onlyCustom[0] || working.containsKey(e.pkg)) && InstalledAppsLoader.matchesSearch(e, q)) filtered.add(e);
            }
            if (adapterRef[0] != null) adapterRef[0].notifyDataSetChanged();
        };

        Runnable notifyChanged = () -> {
            refreshPills.run();
            if (onlyCustom[0]) applyFilter.run(); else if (adapterRef[0] != null) adapterRef[0].notifyDataSetChanged();
            if (cb != null) cb.onChanged(new LinkedHashMap<>(working));
        };

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public InstalledAppsLoader.AppEntry getItem(int p) { return filtered.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override
            public View getView(int pos, View cv, ViewGroup parent) {
                InstalledAppsLoader.AppEntry item = getItem(pos);
                LinearLayout row = (cv instanceof LinearLayout && cv.getTag() instanceof BottomSheetScaffold.AppRowHolder)
                        ? (LinearLayout) cv : BottomSheetScaffold.buildPerAppRow(ctx, 1.35f, 0.95f, 6);
                BottomSheetScaffold.AppRowHolder h = (BottomSheetScaffold.AppRowHolder) row.getTag();
                Integer modeObj = working.get(item.pkg);
                int stored = modeObj != null ? RotationPolicy.sanitizeRotationMode(modeObj) : RotationPolicy.ROTATION_MODE_DEFAULT;
                int eff = stored != RotationPolicy.ROTATION_MODE_DEFAULT ? stored : RotationPolicy.defaultRotationModeFor(item.isHomeLauncher);

                h.icon.setImageDrawable(item.icon);
                h.title.setText(item.label);
                h.title.setTypeface((item.isDefaultHome || stored != RotationPolicy.ROTATION_MODE_DEFAULT) ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                h.pkg.setText(item.pkg);

                String forceLabel = eff == RotationPolicy.ROTATION_MODE_PORTRAIT ? "Portrait"
                        : eff == RotationPolicy.ROTATION_MODE_LANDSCAPE ? "Landscape"
                        : eff == RotationPolicy.ROTATION_MODE_FORCE ? "Both" : "Force";
                int fBg = eff == RotationPolicy.ROTATION_MODE_LANDSCAPE ? R.color.md_secondary_container : R.color.md_primary_container;
                int fTx = eff == RotationPolicy.ROTATION_MODE_LANDSCAPE ? R.color.md_on_secondary_container : R.color.md_on_primary_container;
                bindModeChip(ctx, h.leftBtn, forceLabel, RotationPolicy.isForcedRotationMode(eff), fBg, fTx);
                bindModeChip(ctx, h.rightBtn, "Native", eff == RotationPolicy.ROTATION_MODE_KEEP, R.color.md_ok_container, R.color.md_ok);

                h.leftBtn.setOnClickListener(v -> {
                    storeMode(working, item.pkg, RotationPolicy.nextCycledForceRotationMode(eff), item.isHomeLauncher);
                    notifyChanged.run();
                });
                h.rightBtn.setOnClickListener(v -> {
                    if (eff != RotationPolicy.ROTATION_MODE_KEEP) {
                        storeMode(working, item.pkg, RotationPolicy.ROTATION_MODE_KEEP, item.isHomeLauncher);
                        notifyChanged.run();
                    }
                });
                return row;
            }
        };
        adapterRef[0] = adapter;
        listView.setAdapter(adapter);

        btnAll.setOnClickListener(v -> { if (onlyCustom[0]) { onlyCustom[0] = false; refreshPills.run(); applyFilter.run(); } });
        btnCustom.setOnClickListener(v -> { if (!onlyCustom[0]) { onlyCustom[0] = true; refreshPills.run(); applyFilter.run(); } });
        btnClear.setOnClickListener(v -> { if (!working.isEmpty()) { working.clear(); notifyChanged.run(); } });
        BottomSheetScaffold.onTextChanged(search, applyFilter);

        Context appCtx = ctx.getApplicationContext();
        Set<String> snap = new LinkedHashSet<>(working.keySet());
        BottomSheetScaffold.scan().execute(() -> {
            List<InstalledAppsLoader.AppEntry> sorted = InstalledAppsLoader.loadWithHomeLaunchers(appCtx, snap, true);
            BottomSheetScaffold.postMain(() -> {
                if (!sheet.dialog.isShowing() || !BottomSheetScaffold.isActivityAlive(ctx)) return;
                allApps.clear(); allApps.addAll(sorted);
                applyFilter.run();
            });
        });
        return BottomSheetScaffold.attachAndShow(sheet, true);
    }

    private static void storeMode(Map<String, Integer> working, String pkg, int targetEff, boolean isHome) {
        int s = RotationPolicy.collapseToStoredRotationMode(targetEff, isHome);
        if (s == RotationPolicy.ROTATION_MODE_DEFAULT) working.remove(pkg); else working.put(pkg, s);
    }

    private static void bindModeChip(Context ctx, TextView tv, String label, boolean active, int bgRes, int txRes) {
        if (active) BottomSheetScaffold.styleChip(ctx, tv, 12, bgRes, txRes, 0, true);
        else BottomSheetScaffold.styleChip(ctx, tv, 12, R.color.md_surface_variant, R.color.md_on_surface_variant, R.color.md_outline, false);
        tv.setText(label);
    }
}
