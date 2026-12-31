package com.realme.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.realme.R;
import com.realme.config.OtaBgProvider;
import java.io.File;

/** BottomSheet for configuring About Device OTA card background (328:124) and text visibility. */
public final class OtaCardBgSheet {

    public interface Callback {
        void onStateChanged(boolean enabled, boolean hideText, long version);
        void onPickImageRequested();
    }

    private OtaCardBgSheet() {}

    public static Dialog show(Context ctx, boolean initEn, boolean initHide, long initVer, Callback cb) {
        BottomSheetScaffold.SheetParts sheet = BottomSheetScaffold.create(
                ctx, ctx.getString(R.string.feat_ota_card_bg), 18, 28, 14, 14);
        int dp1 = BottomSheetScaffold.dp(ctx, 1);
        Context appCtx = ctx.getApplicationContext();

        AspectCardFrame previewFrame = new AspectCardFrame(ctx, dp1 * 16f);
        BottomSheetScaffold.styleRoundedBg(ctx, previewFrame, 16, R.color.md_surface_variant);
        previewFrame.setClipToOutline(true);

        ImageView previewImg = new ImageView(ctx);
        previewImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        previewFrame.addView(previewImg, full);

        TextView placeholder = new TextView(ctx);
        placeholder.setText("No image (984×372)");
        placeholder.setTextColor(ctx.getColor(R.color.md_on_surface_variant));
        placeholder.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        placeholder.setGravity(Gravity.CENTER);
        previewFrame.addView(placeholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sample = new LinearLayout(ctx);
        sample.setOrientation(LinearLayout.VERTICAL);
        sample.setPadding(dp1 * 16, dp1 * 12, dp1 * 16, dp1 * 12);
        sample.setGravity(Gravity.CENTER_VERTICAL);
        TextView st = new TextView(ctx);
        st.setText("realme UI 4.0"); st.setTextColor(ctx.getColor(R.color.md_on_surface));
        st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16); st.setTypeface(Typeface.DEFAULT_BOLD);
        TextView ss = new TextView(ctx);
        ss.setText("ColorOS 13.1 • Up to date"); ss.setTextColor(ctx.getColor(R.color.md_on_surface_variant));
        ss.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sample.addView(st); sample.addView(ss);
        previewFrame.addView(sample, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.bottomMargin = dp1 * 14;
        sheet.root.addView(previewFrame, pLp);

        boolean[] enabled = {initEn}, hideText = {initHide}, hasImg = {false};
        long[] version = {initVer};
        int[] previewGen = {0};

        LinearLayout hideRow = new LinearLayout(ctx);
        hideRow.setGravity(Gravity.CENTER_VERTICAL);
        hideRow.setPadding(0, dp1 * 6, 0, dp1 * 10);
        TextView hideLbl = new TextView(ctx);
        hideLbl.setText("Hide"); hideLbl.setTextColor(ctx.getColor(R.color.md_on_surface));
        hideLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        LinearLayout.LayoutParams hlLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlLp.rightMargin = dp1 * 12;
        hideRow.addView(hideLbl, hlLp);
        Switch swHide = new Switch(ctx);
        swHide.setChecked(initHide);
        hideRow.addView(swHide);
        hideLbl.setOnClickListener(v -> swHide.toggle());
        sheet.root.addView(hideRow);

        LinearLayout btnRow = new LinearLayout(ctx);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp1 * 8;
        TextView btnRemove = BottomSheetScaffold.makePillButton(ctx, "Remove", R.color.md_danger_container, R.color.md_danger, 14, 99, 16, 12);
        TextView btnPick = BottomSheetScaffold.makePillButton(ctx, "Pick", R.color.md_primary_container, R.color.md_on_primary_container, 14, 99, 16, 12);
        LinearLayout.LayoutParams rmLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rmLp.rightMargin = dp1 * 10;
        btnRow.addView(btnRemove, rmLp);
        btnRow.addView(btnPick, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sheet.root.addView(btnRow, brLp);

        hasImg[0] = bindPreview(previewImg, placeholder, sample, btnRemove, hideText[0],
                OtaBgImageStore.getCachedPreviewIfFresh(OtaBgProvider.getImageFile(appCtx)));

        int initGen = previewGen[0];
        BottomSheetScaffold.io().execute(() -> {
            Bitmap bmp = OtaBgImageStore.loadOrCachePreview(OtaBgProvider.getImageFile(appCtx));
            BottomSheetScaffold.postMain(() -> {
                if (initGen == previewGen[0] && sheet.dialog.isShowing() && BottomSheetScaffold.isActivityAlive(ctx)) {
                    hasImg[0] = bindPreview(previewImg, placeholder, sample, btnRemove, hideText[0], bmp);
                }
            });
        });

        swHide.setOnCheckedChangeListener((b, c) -> {
            hideText[0] = c;
            sample.setVisibility(hasImg[0] && !c ? View.VISIBLE : View.INVISIBLE);
            if (cb != null) cb.onStateChanged(enabled[0], hideText[0], version[0]);
        });
        btnPick.setOnClickListener(v -> { sheet.dialog.dismiss(); if (cb != null) cb.onPickImageRequested(); });
        btnRemove.setOnClickListener(v -> {
            int gen = ++previewGen[0];
            btnRemove.setEnabled(false);
            BottomSheetScaffold.io().execute(() -> {
                File f = OtaBgProvider.getImageFile(appCtx);
                boolean ok = !f.isFile() || f.delete();
                if (ok) OtaBgImageStore.clearPreviewCache();
                BottomSheetScaffold.postMain(() -> {
                    if (gen != previewGen[0]) return;
                    if (!ok) {
                        if (sheet.dialog.isShowing() && BottomSheetScaffold.isActivityAlive(ctx)) btnRemove.setEnabled(hasImg[0]);
                        Toast.makeText(appCtx, "Cannot remove image", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    enabled[0] = false;
                    version[0] = System.currentTimeMillis();
                    hasImg[0] = false;
                    if (sheet.dialog.isShowing() && BottomSheetScaffold.isActivityAlive(ctx)) {
                        bindPreview(previewImg, placeholder, sample, btnRemove, hideText[0], null);
                    }
                    if (cb != null) cb.onStateChanged(false, hideText[0], version[0]);
                    Toast.makeText(appCtx, "OTA background removed", Toast.LENGTH_SHORT).show();
                });
            });
        });
        return BottomSheetScaffold.attachAndShow(sheet, false);
    }

    public static void importImageAsync(Context ctx, Uri uri, Runnable onSuccess, Runnable onError) {
        Context appCtx = ctx.getApplicationContext();
        BottomSheetScaffold.io().execute(() -> {
            boolean ok = OtaBgImageStore.importAndSaveImage(appCtx, uri);
            if (ok) OtaBgImageStore.clearPreviewCache();
            BottomSheetScaffold.postMain(() -> {
                if (ok && onSuccess != null) onSuccess.run();
                else if (!ok && onError != null) onError.run();
            });
        });
    }

    static void clearPreviewCache() { OtaBgImageStore.clearPreviewCache(); }

    private static boolean bindPreview(ImageView img, TextView placeholder, View sample, TextView btnRemove, boolean hideText, Bitmap bmp) {
        boolean has = bmp != null && !bmp.isRecycled();
        if (has) img.setImageBitmap(bmp); else img.setImageDrawable(null);
        img.setVisibility(has ? View.VISIBLE : View.GONE);
        placeholder.setVisibility(has ? View.GONE : View.VISIBLE);
        sample.setVisibility(has && !hideText ? View.VISIBLE : View.INVISIBLE);
        btnRemove.setEnabled(has);
        btnRemove.setAlpha(has ? 1f : 0.45f);
        return has;
    }

    private static final class AspectCardFrame extends FrameLayout {
        AspectCardFrame(Context ctx, float radiusPx) {
            super(ctx);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radiusPx); }
            });
        }
        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (w > 0) {
                int h = Math.round(w * (OtaBgImageStore.TARGET_ASPECT_H / (float) OtaBgImageStore.TARGET_ASPECT_W));
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                return;
            }
            super.onMeasure(wSpec, hSpec);
        }
    }
}
