package com.realme.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import com.realme.R;
import com.realme.config.ActionCatalog;
import com.realme.config.ActionSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** BottomSheet action picker with tabs (Basic / Tiles / Apps / Shortcuts) and live search. */
public final class ActionPickerSheet {

    public interface OnActionSelected { void onSelected(String spec); }

    private static volatile List<ActionCatalog.ActionItem> sTiles, sApps, sShortcuts;

    private static final class RowHolder { TextView primary, secondary; }

    private ActionPickerSheet() {}

    public static void preloadAsync(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        BottomSheetScaffold.scan().execute(() -> ensureCaches(appCtx));
    }

    private static void ensureCaches(Context appCtx) {
        if (sTiles == null) sTiles = ActionCatalog.scanThirdPartyTiles(appCtx);
        if (sApps == null) sApps = ActionCatalog.scanLaunchableApps(appCtx);
        if (sShortcuts == null) sShortcuts = ActionCatalog.scanAppShortcuts(appCtx);
    }

    public static Dialog show(Context ctx, String title, String currentSpec, OnActionSelected callback) {
        BottomSheetScaffold.SheetParts sheet = BottomSheetScaffold.create(ctx, title, 19, 34, 14, 12);
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        EditText search = BottomSheetScaffold.addSearchBox(ctx, sheet.root, 11, 10);

        HorizontalScrollView tabScroll = new HorizontalScrollView(ctx);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(ctx);
        tabScroll.addView(tabRow);
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabLp.bottomMargin = dp1 * 10;
        sheet.root.addView(tabScroll, tabLp);

        String[] titles = {"Basic", "Tiles", "Apps", "Shortcuts"};
        TextView[] tabs = new TextView[titles.length];
        int[] activeCat = {initialCategory(currentSpec)};

        int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.52f);
        ListView list = BottomSheetScaffold.addMaxHeightListView(ctx, sheet.root, maxH, 4);

        List<ActionCatalog.ActionItem> filtered = new ArrayList<>();
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public ActionCatalog.ActionItem getItem(int p) { return filtered.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override
            public View getView(int p, View cv, ViewGroup parent) {
                ActionCatalog.ActionItem item = getItem(p);
                LinearLayout row = (cv instanceof LinearLayout && cv.getTag() instanceof RowHolder)
                        ? (LinearLayout) cv : buildItemRow(ctx);
                RowHolder h = (RowHolder) row.getTag();
                boolean sel = TextUtils.equals(item.spec, currentSpec);
                h.primary.setText(sel ? ("✓  " + item.label) : item.label);
                h.primary.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                h.primary.setTextColor(ctx.getColor(sel ? R.color.md_on_primary_container : R.color.md_on_surface));
                if (!TextUtils.isEmpty(item.subtitle)) {
                    h.secondary.setVisibility(View.VISIBLE);
                    h.secondary.setText(item.subtitle);
                    h.secondary.setTextColor(ctx.getColor(sel ? R.color.md_on_primary_container : R.color.md_on_surface_variant));
                } else {
                    h.secondary.setVisibility(View.GONE);
                }
                BottomSheetScaffold.styleRoundedBg(ctx, row, 16, sel ? R.color.md_primary_container : 0);
                return row;
            }
        };
        list.setAdapter(adapter);

        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filtered.clear();
            List<ActionCatalog.ActionItem> src;
            if (!q.isEmpty()) {
                src = new ArrayList<>(ActionCatalog.getBuiltinActions());
                if (sTiles != null) src.addAll(sTiles);
                if (sApps != null) src.addAll(sApps);
                if (sShortcuts != null) src.addAll(sShortcuts);
            } else {
                src = categorySource(activeCat[0]);
            }
            for (ActionCatalog.ActionItem it : src) {
                if (q.isEmpty() || it.label.toLowerCase(Locale.ROOT).contains(q)
                        || it.subtitle.toLowerCase(Locale.ROOT).contains(q)
                        || it.spec.toLowerCase(Locale.ROOT).contains(q)) {
                    filtered.add(it);
                }
            }
            adapter.notifyDataSetChanged();
        };

        Runnable styleTabs = () -> {
            for (int i = 0; i < tabs.length; i++) {
                boolean on = (i == activeCat[0]);
                BottomSheetScaffold.styleChip(ctx, tabs[i], 20,
                        on ? R.color.md_primary_container : R.color.md_surface_variant,
                        on ? R.color.md_on_primary_container : R.color.md_on_surface_variant, 0, on);
            }
        };

        for (int i = 0; i < titles.length; i++) {
            int cat = i;
            TextView tv = new TextView(ctx);
            tv.setText(titles[i]);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setPadding(dp1 * 14, dp1 * 8, dp1 * 14, dp1 * 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp1 * 8;
            tv.setOnClickListener(v -> { activeCat[0] = cat; styleTabs.run(); refresh.run(); });
            tabs[i] = tv;
            tabRow.addView(tv, lp);
        }
        styleTabs.run();
        refresh.run();

        if (sTiles == null || sApps == null || sShortcuts == null) {
            Context appCtx = ctx.getApplicationContext();
            BottomSheetScaffold.scan().execute(() -> {
                ensureCaches(appCtx);
                BottomSheetScaffold.postMain(() -> {
                    if (sheet.dialog.isShowing() && BottomSheetScaffold.isActivityAlive(ctx)) refresh.run();
                });
            });
        }
        BottomSheetScaffold.onTextChanged(search, refresh);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos < 0 || pos >= filtered.size()) return;
            sheet.dialog.dismiss();
            if (callback != null) callback.onSelected(filtered.get(pos).spec);
        });
        return BottomSheetScaffold.attachAndShow(sheet, true);
    }

    private static int initialCategory(String spec) {
        ActionSpec p = ActionSpec.parse(spec);
        if (p == null) return ActionCatalog.CATEGORY_BUILTIN;
        switch (p.type) {
            case TILE: return ActionCatalog.CATEGORY_TILES;
            case APP: return ActionCatalog.CATEGORY_APPS;
            case SHORTCUT: return ActionCatalog.CATEGORY_SHORTCUTS;
            default: return ActionCatalog.CATEGORY_BUILTIN;
        }
    }

    private static List<ActionCatalog.ActionItem> categorySource(int cat) {
        if (cat == ActionCatalog.CATEGORY_TILES) return sTiles != null ? sTiles : Collections.emptyList();
        if (cat == ActionCatalog.CATEGORY_APPS) return sApps != null ? sApps : Collections.emptyList();
        if (cat == ActionCatalog.CATEGORY_SHORTCUTS) return sShortcuts != null ? sShortcuts : Collections.emptyList();
        return ActionCatalog.getBuiltinActions();
    }

    private static LinearLayout buildItemRow(Context ctx) {
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp1 * 14, dp1 * 11, dp1 * 14, dp1 * 11);
        RowHolder h = new RowHolder();
        h.primary = new TextView(ctx); h.primary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        h.secondary = new TextView(ctx); h.secondary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        row.addView(h.primary);
        row.addView(h.secondary);
        row.setTag(h);
        return row;
    }
}
