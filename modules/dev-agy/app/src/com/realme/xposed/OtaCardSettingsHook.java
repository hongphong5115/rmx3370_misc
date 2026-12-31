package com.realme.xposed;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.config.OtaBgProvider;
import com.realme.xposed.common.ColorOs13Symbols;
import com.realme.xposed.common.ReflectCache;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/** Custom rounded banner background (328:124) on About Device OTA update card in Settings. */
final class OtaCardSettingsHook {

    private static final float CARD_CORNER_RADIUS_DP = 16f;
    private static final int MAX_DECODE_DIM_PX = 1440;

    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Object, WeakReference<View>> sTrackedPrefs = new WeakHashMap<>();
    private static final WeakHashMap<View, Drawable> sOrigBackgrounds = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> sOrigVisibility = new WeakHashMap<>();

    private static final Object BITMAP_LOCK = new Object();
    private static volatile Bitmap sCachedBitmap;
    private static volatile long sCachedVersion = -1L, sLoadingVersion = -1L;

    private static volatile Field sHolderItemViewField, sAnimViewField;
    private static volatile Field[] sContentViewFields = new Field[0];
    private static volatile Method sAnimStopMethod;
    private static volatile boolean sAnimStopChecked = false, sResIdsResolved = false;
    private static volatile int sLogoAnimResId = 0;
    private static volatile int[] sContentResIds = new int[0];

    private OtaCardSettingsHook() {}

    static void init(ClassLoader cl) {
        Class<?> prefCls = ReflectCache.findClass(cl, ColorOs13Symbols.SETTINGS_OTA_PREF_CLS);
        if (prefCls == null) return;
        sAnimViewField = ReflectCache.findFieldOptional(prefCls, ColorOs13Symbols.SETTINGS_R8_OTA_ANIM_FIELD);
        String[] fNames = ColorOs13Symbols.SETTINGS_R8_OTA_CONTENT_FIELDS;
        Field[] fields = new Field[fNames.length];
        for (int i = 0; i < fNames.length; i++) fields[i] = ReflectCache.findFieldOptional(prefCls, fNames[i]);
        sContentViewFields = fields;

        ReflectCache.hookAll(prefCls, "onBindViewHolder", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject == null || param.args == null || param.args.length == 0 || param.args[0] == null) return;
                if (sHolderItemViewField == null) sHolderItemViewField = ReflectCache.findField(param.args[0].getClass(), "itemView");
                Object itemObj = ReflectCache.getObject(sHolderItemViewField, param.args[0]);
                if (itemObj instanceof View) {
                    View v = (View) itemObj;
                    sTrackedPrefs.put(param.thisObject, new WeakReference<>(v));
                    applyCard(param.thisObject, v);
                }
            }
        });

        XC_MethodHook reapply = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object pref = param.thisObject;
                if (pref == null) return;
                Runnable task = () -> {
                    WeakReference<View> ref = sTrackedPrefs.get(pref);
                    View v = ref != null ? ref.get() : null;
                    if (v != null) applyCard(pref, v);
                };
                if (Looper.myLooper() == Looper.getMainLooper()) task.run();
                else sMainHandler.post(task);
            }
        };
        for (String m : ColorOs13Symbols.SETTINGS_R8_OTA_REAPPLY_METHODS) ReflectCache.hookAll(prefCls, m, reapply);
    }

    static void onConfigUpdated(ConfigData oldCfg, ConfigData newCfg) {
        if (newCfg == null) return;
        if (!newCfg.otaCardBgEnabled) {
            synchronized (BITMAP_LOCK) { sCachedBitmap = null; sCachedVersion = -1L; sLoadingVersion = -1L; }
        }
        if (oldCfg != null && oldCfg.otaCardBgEnabled == newCfg.otaCardBgEnabled
                && oldCfg.otaCardHideText == newCfg.otaCardHideText
                && oldCfg.otaCardBgVersion == newCfg.otaCardBgVersion) return;
        sMainHandler.post(OtaCardSettingsHook::refreshTrackedCards);
    }

    private static void refreshTrackedCards() {
        for (Map.Entry<Object, WeakReference<View>> e : new ArrayList<>(sTrackedPrefs.entrySet())) {
            View v = e.getValue() != null ? e.getValue().get() : null;
            if (e.getKey() != null && v != null && v.isAttachedToWindow()) applyCard(e.getKey(), v);
        }
    }

    private static void applyCard(Object prefObj, View itemView) {
        Context ctx = itemView.getContext();
        ConfigData cfg = SettingsHook.getConfig(ctx);
        View cardView = findCardContainer(itemView);
        if (cardView == null) return;
        if (!cfg.otaCardBgEnabled) {
            restoreOriginalCard(prefObj, cardView);
            return;
        }
        Bitmap bmp;
        boolean isLoaded, isLoading;
        synchronized (BITMAP_LOCK) {
            boolean recycled = sCachedBitmap != null && sCachedBitmap.isRecycled();
            isLoaded = (sCachedVersion == cfg.otaCardBgVersion) && !recycled;
            isLoading = (sLoadingVersion == cfg.otaCardBgVersion);
            bmp = isLoaded ? sCachedBitmap : null;
        }
        if (!isLoaded) {
            if (!isLoading && ctx != null) requestBitmapLoadAsync(ctx.getApplicationContext(), cfg.otaCardBgVersion);
            return;
        }
        if (bmp != null) {
            Drawable cur = cardView.getBackground();
            if (!sOrigBackgrounds.containsKey(cardView) && !(cur instanceof CenterCropRoundedDrawable)) {
                sOrigBackgrounds.put(cardView, cur);
            }
            if (!(cur instanceof CenterCropRoundedDrawable) || ((CenterCropRoundedDrawable) cur).mBitmap != bmp) {
                float r = CARD_CORNER_RADIUS_DP * cardView.getResources().getDisplayMetrics().density;
                cardView.setBackground(new CenterCropRoundedDrawable(bmp, r));
            }
            applyContentVisibility(prefObj, cardView, cfg.otaCardHideText);
        } else {
            restoreOriginalCard(prefObj, cardView);
        }
    }

    private static void restoreOriginalCard(Object prefObj, View cardView) {
        if (cardView.getBackground() instanceof CenterCropRoundedDrawable) {
            cardView.setBackground(sOrigBackgrounds.remove(cardView));
        }
        applyContentVisibility(prefObj, cardView, false);
    }

    private static void requestBitmapLoadAsync(Context appCtx, long version) {
        if (appCtx == null) return;
        synchronized (BITMAP_LOCK) {
            if (sLoadingVersion == version
                    || (sCachedVersion == version && (sCachedBitmap == null || !sCachedBitmap.isRecycled()))) return;
            sLoadingVersion = version;
        }
        Handler bg = SettingsHook.CONFIG.getBackgroundHandler();
        if (bg == null) { synchronized (BITMAP_LOCK) { if (sLoadingVersion == version) sLoadingVersion = -1L; } return; }
        bg.post(() -> {
            Bitmap decoded = decodeDownsampled(appCtx);
            boolean shouldRefresh = false;
            synchronized (BITMAP_LOCK) {
                if (sLoadingVersion == version) {
                    sLoadingVersion = -1L;
                    ConfigData cur = SettingsHook.CONFIG.get();
                    if (cur != null && cur.otaCardBgEnabled && cur.otaCardBgVersion == version) {
                        sCachedBitmap = decoded;
                        sCachedVersion = version;
                        shouldRefresh = true;
                    }
                }
            }
            if (shouldRefresh) sMainHandler.post(OtaCardSettingsHook::refreshTrackedCards);
        });
    }

    private static Bitmap decodeDownsampled(Context appCtx) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = appCtx.getContentResolver().openInputStream(OtaBgProvider.CONTENT_URI)) {
            if (is == null) return null;
            BitmapFactory.decodeStream(is, null, bounds);
        } catch (IOException | RuntimeException e) {
            ReflectCache.logOnce("ota-bounds", "OtaCard decode bounds err", e);
            return null;
        }
        int sample = 1;
        while ((bounds.outWidth / sample) > MAX_DECODE_DIM_PX || (bounds.outHeight / sample) > MAX_DECODE_DIM_PX) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try (InputStream is = appCtx.getContentResolver().openInputStream(OtaBgProvider.CONTENT_URI)) {
            return is != null ? BitmapFactory.decodeStream(is, null, opts) : null;
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            ReflectCache.logOnce("ota-decode", "OtaCard decode err", e);
            return null;
        }
    }

    private static void applyContentVisibility(Object prefObj, View cardView, boolean hide) {
        if (!sResIdsResolved && cardView.getContext() != null) {
            android.content.res.Resources res = cardView.getContext().getResources();
            String pkg = cardView.getContext().getPackageName();
            sLogoAnimResId = res.getIdentifier(ColorOs13Symbols.SETTINGS_OTA_RES_LOGO_ANIM, "id", pkg);
            int[] ids = new int[ColorOs13Symbols.SETTINGS_OTA_RES_CONTENT_IDS.length + 2];
            int n = 0;
            ids[n++] = android.R.id.title;
            ids[n++] = android.R.id.summary;
            for (String name : ColorOs13Symbols.SETTINGS_OTA_RES_CONTENT_IDS) {
                int id = res.getIdentifier(name, "id", pkg);
                if (id != 0) ids[n++] = id;
            }
            sContentResIds = java.util.Arrays.copyOf(ids, n);
            sResIdsResolved = true;
        }

        View anim = sLogoAnimResId != 0 ? cardView.findViewById(sLogoAnimResId) : null;
        if (anim == null) anim = readView(sAnimViewField, prefObj);
        if (hide && anim != null) {
            if (!sAnimStopChecked) {
                sAnimStopMethod = ReflectCache.findMethodOptional(anim.getClass(), ColorOs13Symbols.SETTINGS_R8_OTA_ANIM_STOP_METHOD);
                sAnimStopChecked = true;
            }
            ReflectCache.invoke(sAnimStopMethod, anim);
            anim.clearAnimation();
        }
        for (int id : sContentResIds) applyHidden(cardView.findViewById(id), hide);
        for (Field f : sContentViewFields) applyHidden(readView(f, prefObj), hide);
    }

    private static View readView(Field f, Object obj) {
        Object v = ReflectCache.getObject(f, obj);
        return (v instanceof View) ? (View) v : null;
    }

    private static void applyHidden(View v, boolean hide) {
        if (v == null) return;
        if (hide) {
            sOrigVisibility.putIfAbsent(v, v.getVisibility());
            if (v.getVisibility() == View.VISIBLE) v.setVisibility(View.INVISIBLE);
        } else {
            Integer orig = sOrigVisibility.remove(v);
            if (orig != null && v.getVisibility() == View.INVISIBLE) v.setVisibility(orig);
        }
    }

    private static View findCardContainer(View root) {
        View found = findCardNode(root);
        return found != null ? found : root;
    }

    private static View findCardNode(View node) {
        if (node == null) return null;
        if (node.getClass().getName().endsWith(ColorOs13Symbols.SETTINGS_OTA_CARD_VIEW_SUFFIX)) return node;
        if (node instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) node;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View found = findCardNode(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class CenterCropRoundedDrawable extends Drawable {
        final Bitmap mBitmap;
        private final float mRadiusPx;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final BitmapShader mShader;
        private final Matrix mMatrix = new Matrix();
        private final RectF mBoundsF = new RectF();

        CenterCropRoundedDrawable(Bitmap bitmap, float radiusPx) {
            mBitmap = bitmap;
            mRadiusPx = radiusPx;
            mShader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            mPaint.setShader(mShader);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            mBoundsF.set(b);
            if (mBitmap == null || mBitmap.isRecycled() || b.isEmpty()) return;
            int bw = mBitmap.getWidth(), bh = mBitmap.getHeight(), vw = b.width(), vh = b.height();
            if (bw <= 0 || bh <= 0 || vw <= 0 || vh <= 0) return;
            float s = Math.max(vw / (float) bw, vh / (float) bh);
            mMatrix.reset();
            mMatrix.setScale(s, s);
            mMatrix.postTranslate(b.left + (vw - bw * s) * 0.5f, b.top + (vh - bh * s) * 0.5f);
            mShader.setLocalMatrix(mMatrix);
        }

        @Override
        public void draw(Canvas canvas) {
            if (mBitmap == null || mBitmap.isRecycled()) return;
            if (mBoundsF.isEmpty() && !getBounds().isEmpty()) onBoundsChange(getBounds());
            canvas.drawRoundRect(mBoundsF, mRadiusPx, mRadiusPx, mPaint);
        }

        @Override public void setAlpha(int a) { mPaint.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter cf) { mPaint.setColorFilter(cf); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
