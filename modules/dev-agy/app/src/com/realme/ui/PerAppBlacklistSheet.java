package com.realme.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import com.realme.R;
import com.realme.config.BarPolicy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Per-app Status Bar & Navigation Bar visibility override BottomSheet. */
public final class PerAppBlacklistSheet {

    public interface OnChanged { void onChanged(Map<String, Integer> appBarModes); }

    private PerAppBlacklistSheet() {}

    public static Dialog show(Context ctx, Map<String, Integer> currentModes, boolean globalHideStatus, boolean globalHideNav, OnChanged cb) {
        BottomSheetScaffold.SheetParts sheet = BottomSheetScaffold.create(ctx, ctx.getString(R.string.feat_per_app), 17, 30, 12, 10);
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        Map<String, Integer> working = BarPolicy.normalizeModes(currentModes);

        EditText search = BottomSheetScaffold.addSearchBox(ctx, sheet.root, 10, 8);
        LinearLayout filterRow = new LinearLayout(ctx);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = dp1 * 8;

        TextView btnAll = BottomSheetScaffold.makeFilterPill(ctx, "All");
        TextView btnCustom = BottomSheetScaffold.makeFilterPill(ctx, "Customized (" + working.size() + ")");
        LinearLayout.LayoutParams f1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        f1.rightMargin = dp1 * 8;
        filterRow.addView(btnAll, f1);
        filterRow.addView(btnCustom);
        sheet.root.addView(filterRow, flp);

        int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.54f);
        ListView listView = BottomSheetScaffold.addMaxHeightListView(ctx, sheet.root, maxH, 4);

        List<InstalledAppsLoader.AppEntry> allApps = new ArrayList<>(), filtered = new ArrayList<>();
        boolean[] onlyCustom = {false};

        Runnable refreshPills = () -> {
            btnCustom.setText("Customized (" + working.size() + ")");
            BottomSheetScaffold.styleFilterPill(ctx, btnAll, !onlyCustom[0]);
            BottomSheetScaffold.styleFilterPill(ctx, btnCustom, onlyCustom[0]);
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
                        ? (LinearLayout) cv : BottomSheetScaffold.buildPerAppRow(ctx, 1f, 1f, 8);
                BottomSheetScaffold.AppRowHolder h = (BottomSheetScaffold.AppRowHolder) row.getTag();
                Integer packedObj = working.get(item.pkg);
                int packed = packedObj != null ? packedObj : BarPolicy.BAR_PACKED_DEFAULT;
                int sMode = BarPolicy.unpackStatusBarMode(packed), nMode = BarPolicy.unpackNavBarMode(packed);

                h.icon.setImageDrawable(item.icon);
                h.title.setText(item.label);
                h.title.setTypeface((item.isDefaultHome || packed != BarPolicy.BAR_PACKED_DEFAULT) ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                h.pkg.setText(item.pkg);
                bindBarPill(ctx, h.leftBtn, "Status", sMode, globalHideStatus);
                bindBarPill(ctx, h.rightBtn, "Nav", nMode, globalHideNav);

                h.leftBtn.setOnClickListener(v -> {
                    updateMode(working, item.pkg, nextMode(sMode, globalHideStatus), nMode, globalHideStatus, globalHideNav);
                    notifyChanged.run();
                });
                h.rightBtn.setOnClickListener(v -> {
                    updateMode(working, item.pkg, sMode, nextMode(nMode, globalHideNav), globalHideStatus, globalHideNav);
                    notifyChanged.run();
                });
                return row;
            }
        };
        adapterRef[0] = adapter;
        listView.setAdapter(adapter);

        btnAll.setOnClickListener(v -> { if (onlyCustom[0]) { onlyCustom[0] = false; refreshPills.run(); applyFilter.run(); } });
        btnCustom.setOnClickListener(v -> { if (!onlyCustom[0]) { onlyCustom[0] = true; refreshPills.run(); applyFilter.run(); } });
        BottomSheetScaffold.onTextChanged(search, applyFilter);

        Context appCtx = ctx.getApplicationContext();
        Set<String> snap = new LinkedHashSet<>(working.keySet());
        BottomSheetScaffold.scan().execute(() -> {
            List<InstalledAppsLoader.AppEntry> sorted = InstalledAppsLoader.loadWithHomeLaunchers(appCtx, snap, false);
            BottomSheetScaffold.postMain(() -> {
                if (!sheet.dialog.isShowing() || !BottomSheetScaffold.isActivityAlive(ctx)) return;
                allApps.clear(); allApps.addAll(sorted);
                applyFilter.run();
            });
        });
        return BottomSheetScaffold.attachAndShow(sheet, true);
    }

    private static void updateMode(Map<String, Integer> working, String pkg, int s, int n, boolean gs, boolean gn) {
        int cs = ((gs && s == BarPolicy.BAR_MODE_HIDE) || (!gs && s == BarPolicy.BAR_MODE_SHOW)) ? BarPolicy.BAR_MODE_DEFAULT : s;
        int cn = ((gn && n == BarPolicy.BAR_MODE_HIDE) || (!gn && n == BarPolicy.BAR_MODE_SHOW)) ? BarPolicy.BAR_MODE_DEFAULT : n;
        int packed = BarPolicy.packBarModes(cs, cn);
        if (packed == BarPolicy.BAR_PACKED_DEFAULT) working.remove(pkg); else working.put(pkg, packed);
    }

    private static int nextMode(int cur, boolean globalHide) {
        boolean nextHidden = !((cur == BarPolicy.BAR_MODE_HIDE) || (cur == BarPolicy.BAR_MODE_DEFAULT && globalHide));
        return nextHidden == globalHide ? BarPolicy.BAR_MODE_DEFAULT : (nextHidden ? BarPolicy.BAR_MODE_HIDE : BarPolicy.BAR_MODE_SHOW);
    }

    private static void bindBarPill(Context ctx, TextView tv, String name, int mode, boolean globalHide) {
        boolean hide = (mode == BarPolicy.BAR_MODE_HIDE) || (mode == BarPolicy.BAR_MODE_DEFAULT && globalHide);
        BottomSheetScaffold.styleChip(ctx, tv, 12,
                hide ? R.color.md_primary_container : R.color.md_ok_container,
                hide ? R.color.md_on_primary_container : R.color.md_ok, 0, true);
        tv.setText(name + (hide ? ": Hide" : ": Show"));
    }
}
