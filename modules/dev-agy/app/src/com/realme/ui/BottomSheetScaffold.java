package com.realme.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import com.realme.R;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Shared Material You UI chrome, BottomSheet scaffold, and background executors. */
final class BottomSheetScaffold {

    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor(daemonFactory("realme-ui-io"));
    private static final ExecutorService SCAN_EXEC = Executors.newSingleThreadExecutor(daemonFactory("realme-ui-scan"));
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static final class SheetParts {
        final Dialog dialog;
        final LinearLayout root;
        SheetParts(Dialog d, LinearLayout r) { dialog = d; root = r; }
    }

    static final class RowHolder {
        View row, textArea;
        TextView sub;
        Switch sw;
    }

    static final class AppRowHolder {
        ImageView icon;
        TextView title, pkg, leftBtn, rightBtn;
    }

    private BottomSheetScaffold() {}

    static ExecutorService io() { return IO_EXEC; }
    static ExecutorService scan() { return SCAN_EXEC; }
    static void postMain(Runnable r) { MAIN.post(r); }
    static void postMainDelayed(Runnable r, long delayMs) { MAIN.postDelayed(r, delayMs); }
    static void removeMain(Runnable r) { MAIN.removeCallbacks(r); }

    static boolean isActivityAlive(Context ctx) {
        if (!(ctx instanceof Activity)) return true;
        Activity act = (Activity) ctx;
        return !act.isFinishing() && !act.isDestroyed();
    }

    private static ThreadFactory daemonFactory(String name) {
        return r -> { Thread t = new Thread(r, name); t.setDaemon(true); return t; };
    }

    static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }

    static SheetParts create(Context ctx, String titleText, int titleSp, int bottomPadDp, int handleMbDp, int titleMbDp) {
        Dialog dialog = new Dialog(ctx, R.style.Theme_Realme_BottomSheet);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        int dp1 = dp(ctx, 1);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_sheet);
        root.setPadding(dp1 * 20, dp1 * 12, dp1 * 20, dp1 * bottomPadDp);

        View handle = new View(ctx);
        styleRoundedBg(ctx, handle, 3, R.color.md_outline);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp1 * 36, dp1 * 4);
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp1 * handleMbDp;
        root.addView(handle, hlp);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(titleText);
        tvTitle.setTextColor(ctx.getColor(R.color.md_on_surface));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, titleSp);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp1 * titleMbDp;
        root.addView(tvTitle, tlp);

        return new SheetParts(dialog, root);
    }

    static Dialog attachAndShow(SheetParts parts, boolean adjustResize) {
        parts.dialog.setContentView(parts.root);
        Window w = parts.dialog.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawableResource(android.R.color.transparent);
            if (adjustResize) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        parts.dialog.show();
        return parts.dialog;
    }

    static EditText addSearchBox(Context ctx, LinearLayout parent, int vertPadDp, int bottomMarginDp) {
        int dp1 = dp(ctx, 1);
        EditText search = new EditText(ctx);
        search.setHint(R.string.search_hint);
        search.setSingleLine(true);
        search.setBackgroundResource(R.drawable.bg_search);
        search.setTextColor(ctx.getColor(R.color.md_on_surface));
        search.setHintTextColor(ctx.getColor(R.color.md_on_surface_variant));
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        search.setPadding(dp1 * 16, dp1 * vertPadDp, dp1 * 16, dp1 * vertPadDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp1 * bottomMarginDp;
        parent.addView(search, lp);
        return search;
    }

    static void onTextChanged(EditText editText, Runnable listener) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { listener.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    static TextView makeFilterPill(Context ctx, String text) {
        int dp1 = dp(ctx, 1);
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp1 * 12, dp1 * 6, dp1 * 12, dp1 * 6);
        return tv;
    }

    static void styleFilterPill(Context ctx, TextView tv, boolean active) {
        if (active) styleChip(ctx, tv, 99, R.color.md_secondary_container, R.color.md_on_secondary_container, 0, true);
        else styleChip(ctx, tv, 99, R.color.md_surface_variant, R.color.md_on_surface_variant, R.color.md_outline, true);
    }

    static void styleChip(Context ctx, TextView tv, int cornerDp, int bgRes, int textRes, int strokeRes, boolean bold) {
        int dp1 = dp(ctx, 1);
        GradientDrawable bg = obtainGradientBg(tv);
        bg.setCornerRadius(dp1 * (float) cornerDp);
        bg.setColor(bgRes != 0 ? ctx.getColor(bgRes) : Color.TRANSPARENT);
        bg.setStroke(strokeRes != 0 ? dp1 : 0, strokeRes != 0 ? ctx.getColor(strokeRes) : Color.TRANSPARENT);
        tv.setTextColor(ctx.getColor(textRes));
        tv.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    static void styleRoundedBg(Context ctx, View view, int cornerDp, int bgRes) {
        GradientDrawable bg = obtainGradientBg(view);
        bg.setCornerRadius(dp(ctx, 1) * (float) cornerDp);
        bg.setColor(bgRes != 0 ? ctx.getColor(bgRes) : Color.TRANSPARENT);
        bg.setStroke(0, Color.TRANSPARENT);
    }

    static TextView makePillButton(Context ctx, String label, int bgRes, int textRes, int sp, int cornerDp, int padH, int padV) {
        int dp1 = dp(ctx, 1);
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(ctx.getColor(textRes));
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);
        btn.setEllipsize(TextUtils.TruncateAt.END);
        styleRoundedBg(ctx, btn, cornerDp, bgRes);
        btn.setPadding(dp1 * padH, dp1 * padV, dp1 * padH, dp1 * padV);
        return btn;
    }

    static View makeDivider(Context ctx, int topMarginDp) {
        int dp1 = dp(ctx, 1);
        View d = new View(ctx);
        d.setBackgroundColor(ctx.getColor(R.color.md_surface_variant));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp1);
        lp.topMargin = dp1 * topMarginDp;
        d.setLayoutParams(lp);
        return d;
    }

    static TextView makeSectionHeader(Context ctx, String text) {
        int dp1 = dp(ctx, 1);
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(ctx.getColor(R.color.md_primary));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp1 * 14; lp.bottomMargin = dp1 * 6; lp.leftMargin = dp1 * 8;
        tv.setLayoutParams(lp);
        return tv;
    }

    static LinearLayout makeCard(Context ctx) {
        int dp1 = dp(ctx, 1);
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp1 * 16, dp1 * 4, dp1 * 16, dp1 * 4);
        return card;
    }

    static RowHolder addSwitchRow(Context ctx, LinearLayout card, String titleText, boolean hasSub, boolean divider) {
        int dp1 = dp(ctx, 1);
        RowHolder h = new RowHolder();
        LinearLayout row = makeItemRow(ctx);
        LinearLayout textArea = makeTitleCol(ctx, titleText, hasSub, R.color.md_primary, h);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.rightMargin = dp1 * 12;
        row.addView(textArea, tlp);
        Switch sw = new Switch(ctx);
        row.addView(sw);
        if (!hasSub) textArea.setOnClickListener(v -> sw.toggle());
        h.row = row; h.textArea = textArea; h.sw = sw;
        card.addView(row);
        if (divider) card.addView(makeDivider(ctx, 0));
        return h;
    }

    static RowHolder addNavRow(Context ctx, LinearLayout card, String titleText, boolean hasSub) {
        int dp1 = dp(ctx, 1);
        RowHolder h = new RowHolder();
        LinearLayout row = makeItemRow(ctx);
        LinearLayout textArea = makeTitleCol(ctx, titleText, hasSub, R.color.md_on_surface_variant, h);
        row.addView(textArea, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chev = new TextView(ctx);
        chev.setText("›");
        chev.setTextColor(ctx.getColor(R.color.md_on_surface_variant));
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        chev.setPadding(dp1 * 8, 0, dp1 * 4, 0);
        row.addView(chev);
        h.row = row; h.textArea = textArea;
        card.addView(row);
        return h;
    }

    static LinearLayout buildPerAppRow(Context ctx, float leftWeight, float rightWeight, int btnPadHDp) {
        int dp1 = dp(ctx, 1);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp1 * 4, dp1 * 10, dp1 * 4, dp1 * 10);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(ctx);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp1 * 34, dp1 * 34);
        ilp.rightMargin = dp1 * 10;
        top.addView(iv, ilp);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setTextColor(ctx.getColor(R.color.md_on_surface));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(title);

        TextView pkg = new TextView(ctx);
        pkg.setTextColor(ctx.getColor(R.color.md_on_surface_variant));
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pkg.setSingleLine(true); pkg.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(pkg);
        top.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(top);

        LinearLayout bottom = new LinearLayout(ctx);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp1 * 8;

        TextView leftBtn = makeChipBtn(ctx, btnPadHDp);
        TextView rightBtn = makeChipBtn(ctx, btnPadHDp);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, leftWeight);
        lLp.rightMargin = dp1 * 8;
        bottom.addView(leftBtn, lLp);
        bottom.addView(rightBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, rightWeight));
        row.addView(bottom, blp);
        row.addView(makeDivider(ctx, 10));

        AppRowHolder h = new AppRowHolder();
        h.icon = iv; h.title = title; h.pkg = pkg; h.leftBtn = leftBtn; h.rightBtn = rightBtn;
        row.setTag(h);
        return row;
    }

    private static TextView makeChipBtn(Context ctx, int padHDp) {
        int dp1 = dp(ctx, 1);
        TextView tv = new TextView(ctx);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(dp1 * padHDp, dp1 * 7, dp1 * padHDp, dp1 * 7);
        return tv;
    }

    private static LinearLayout makeItemRow(Context ctx) {
        int dp1 = dp(ctx, 1);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp1 * 56);
        row.setPadding(0, dp1 * 10, 0, dp1 * 10);
        return row;
    }

    private static LinearLayout makeTitleCol(Context ctx, String titleText, boolean hasSub, int subColorRes, RowHolder h) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText(titleText);
        title.setTextColor(ctx.getColor(R.color.md_on_surface));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        col.addView(title);
        if (hasSub) {
            TextView sub = new TextView(ctx);
            sub.setTextColor(ctx.getColor(subColorRes));
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            sub.setSingleLine(true); sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 2);
            col.addView(sub, slp);
            h.sub = sub;
        }
        return col;
    }

    static ListView addMaxHeightListView(Context ctx, LinearLayout parent, int maxHeightPx, int dividerHeightDp) {
        ListView lv = new MaxHeightListView(ctx, maxHeightPx);
        lv.setDivider(null);
        lv.setDividerHeight(dp(ctx, 1) * dividerHeightDp);
        parent.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return lv;
    }

    private static final class MaxHeightListView extends ListView {
        private final int mMaxHeightPx;
        MaxHeightListView(Context ctx, int maxHeightPx) { super(ctx); mMaxHeightPx = maxHeightPx; }
        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int mode = MeasureSpec.getMode(hSpec);
            int size = MeasureSpec.getSize(hSpec);
            int clamped = (mode == MeasureSpec.UNSPECIFIED) ? mMaxHeightPx : Math.min(size, mMaxHeightPx);
            super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(clamped, MeasureSpec.AT_MOST));
        }
    }

    private static GradientDrawable obtainGradientBg(View view) {
        Drawable existing = view.getBackground();
        if (existing instanceof GradientDrawable) return (GradientDrawable) existing;
        GradientDrawable bg = new GradientDrawable();
        view.setBackground(bg);
        return bg;
    }
}
