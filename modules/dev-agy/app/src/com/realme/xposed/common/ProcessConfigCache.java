package com.realme.xposed.common;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.text.TextUtils;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import com.realme.config.ConfigData;
import com.realme.config.ConfigStore;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Per-process thread-safe config cache backed exclusively by Vector-isolated XSharedPreferences.
 * Reacts to payload-free ACTION_RELOAD broadcasts by re-reading the com.realme-owned prefs file.
 */
public final class ProcessConfigCache {

    public interface Listener { void onConfigChanged(ConfigData oldCfg, ConfigData newCfg); }

    private final String mTag;
    private final AtomicBoolean mStarted = new AtomicBoolean(false);
    private final Object mPublishLock = new Object();
    private final CopyOnWriteArrayList<Listener> mListeners = new CopyOnWriteArrayList<>();

    private volatile ConfigData mConfig = new ConfigData();
    private volatile String mLastCanonicalJson;
    private volatile Handler mBgHandler;
    private volatile XSharedPreferences mPrefs;

    public ProcessConfigCache(String tag) {
        mTag = (tag != null && !tag.isEmpty()) ? tag : "xposed";
    }

    public ConfigData get() { return mConfig; }
    public boolean isStarted() { return mStarted.get(); }
    public Handler getBackgroundHandler() { return mBgHandler; }

    public void addListener(Listener listener) {
        if (listener != null) mListeners.addIfAbsent(listener);
    }

    public void bindToApplicationCreate() {
        ReflectCache.hook(Application.class, "onCreate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!(param.thisObject instanceof Context)) return;
                ensureStarted(resolveAppContext((Context) param.thisObject));
            }
        });
    }

    public boolean ensureStarted(Context ctx) {
        if (ctx == null) return false;
        if (!mStarted.compareAndSet(false, true)) return true;
        Context appCtx = resolveAppContext(ctx);
        HandlerThread thread = new HandlerThread("realme-cfg-" + mTag, Process.THREAD_PRIORITY_BACKGROUND);
        thread.setDaemon(true);
        try {
            thread.start();
            Handler bgHandler = new Handler(thread.getLooper());
            mBgHandler = bgHandler;
            reloadFromPrefs(true);
            registerReloadReceiver(appCtx, bgHandler);
            return true;
        } catch (RuntimeException e) {
            ReflectCache.logOnce("cfg-start:" + mTag, mTag + " ProcessConfigCache start failed", e);
            thread.quitSafely();
            mStarted.set(false);
            return false;
        }
    }

    private void registerReloadReceiver(Context appCtx, Handler bgHandler) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent != null && ConfigStore.ACTION_RELOAD.equals(intent.getAction())) {
                    reloadFromPrefs(false);
                }
            }
        };
        try {
            appCtx.registerReceiver(
                    receiver,
                    new IntentFilter(ConfigStore.ACTION_RELOAD),
                    null,
                    bgHandler,
                    Context.RECEIVER_EXPORTED);
        } catch (RuntimeException e) {
            ReflectCache.logOnce("cfg-reload-rx:" + mTag, mTag + " reload receiver register failed", e);
        }
    }

    private void reloadFromPrefs(boolean initial) {
        ConfigData prev, next;
        synchronized (mPublishLock) {
            next = readIsolatedPrefs(initial);
            String canonical = null;
            try { canonical = next.toJsonString(); }
            catch (RuntimeException e) { ReflectCache.logOnce("cfg-json", "Serialize err", e); }
            if (!initial && canonical != null && canonical.equals(mLastCanonicalJson)) return;
            prev = mConfig;
            mConfig = next;
            if (canonical != null) mLastCanonicalJson = canonical;
        }
        for (Listener listener : mListeners) {
            try { listener.onConfigChanged(prev, next); }
            catch (RuntimeException e) {
                ReflectCache.logOnce("cfg-notify:" + mTag + ":" + listener.getClass().getSimpleName(),
                        mTag + " config listener error", e);
            }
        }
    }

    private ConfigData readIsolatedPrefs(boolean initial) {
        try {
            XSharedPreferences prefs = mPrefs;
            if (prefs == null) {
                prefs = new XSharedPreferences(ConfigStore.PACKAGE_NAME, ConfigStore.PREFS_NAME);
                prefs.makeWorldReadable();
                mPrefs = prefs;
            } else if (prefs.hasFileChanged()) {
                prefs.reload();
            } else if (!initial) {
                // Re-open on explicit ACTION_RELOAD to defeat 1s mtime / same-length FS granularity.
                prefs = new XSharedPreferences(ConfigStore.PACKAGE_NAME, ConfigStore.PREFS_NAME);
                prefs.makeWorldReadable();
                mPrefs = prefs;
            }
            String raw = prefs.getString(ConfigStore.PREF_CONFIG_JSON, null);
            ConfigData parsed = !TextUtils.isEmpty(raw) ? ConfigData.parseValidatedJson(raw) : null;
            return parsed != null ? parsed : new ConfigData();
        } catch (RuntimeException e) {
            ReflectCache.logOnce("cfg-read:" + mTag, mTag + " XSharedPreferences read err", e);
            return initial ? new ConfigData() : mConfig;
        }
    }

    private static Context resolveAppContext(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        return appCtx != null ? appCtx : ctx;
    }
}
