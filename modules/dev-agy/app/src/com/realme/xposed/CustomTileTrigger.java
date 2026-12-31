package com.realme.xposed;

import android.content.ComponentName;
import android.content.Context;
import android.text.TextUtils;
import de.robv.android.xposed.XposedHelpers;
import com.realme.xposed.common.ReflectCache;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Triggers built-in or arbitrary 3rd-party QS tiles (pinned or temporary) inside QSTileHost. */
final class CustomTileTrigger {

    private static final int MAX_POLL_ATTEMPTS = 12;
    private static volatile WeakReference<Object> sQsTileHostRef;
    private static final Set<String> sActiveTempSpecs = ConcurrentHashMap.newKeySet();

    private CustomTileTrigger() {}

    static void setQsTileHost(Object host) {
        sQsTileHostRef = host != null ? new WeakReference<>(host) : null;
    }

    @SuppressWarnings("unchecked")
    static boolean triggerExistingBuiltInTile(String specName) {
        Object host = sQsTileHostRef != null ? sQsTileHostRef.get() : null;
        if (host == null || TextUtils.isEmpty(specName)) return false;
        try {
            Map<String, Object> tiles = (Map<String, Object>) XposedHelpers.getObjectField(host, "mTiles");
            Object tile = tiles != null ? tiles.get(specName) : null;
            if (tile != null) { XposedHelpers.callMethod(tile, "click", (Object) null); return true; }
        } catch (Throwable t) { ReflectCache.logOnce("tile-builtin:" + specName, "triggerBuiltInTile err", t); }
        return false;
    }

    @SuppressWarnings("unchecked")
    static boolean triggerExistingHostTile(String pkg, String cls) {
        Object host = sQsTileHostRef != null ? sQsTileHostRef.get() : null;
        if (host == null || TextUtils.isEmpty(pkg) || TextUtils.isEmpty(cls)) return false;
        ComponentName cn = new ComponentName(pkg, cls);
        String full = "custom(" + cn.flattenToString() + ")", shrt = "custom(" + cn.flattenToShortString() + ")";
        try {
            Map<String, Object> tiles = (Map<String, Object>) XposedHelpers.getObjectField(host, "mTiles");
            if (tiles == null) return false;
            for (Map.Entry<String, Object> e : tiles.entrySet()) {
                String k = e.getKey();
                if (k != null && (k.equals(full) || k.equals(shrt) || (k.contains(pkg) && k.contains(cls)))) {
                    XposedHelpers.callMethod(e.getValue(), "click", (Object) null);
                    return true;
                }
            }
        } catch (Throwable t) { ReflectCache.logOnce("tile-host:" + cls, "triggerHostTile err", t); }
        return false;
    }

    static void triggerCustomTile(Context ctx, String pkg, String cls) {
        if (triggerExistingHostTile(pkg, cls)) return;
        Object host = sQsTileHostRef != null ? sQsTileHostRef.get() : null;
        if (host == null) { SystemQuickActions.toast(ctx, "QSTileHost not ready"); return; }
        String spec = "custom(" + new ComponentName(pkg, cls).flattenToString() + ")";
        if (!sActiveTempSpecs.add(spec)) return;
        Object tile = null, token = new Object();
        boolean listening = false;
        try {
            tile = XposedHelpers.callMethod(host, "createTile", spec);
            if (tile == null) { sActiveTempSpecs.remove(spec); SystemQuickActions.toast(ctx, "Cannot create tile: " + cls); return; }
            XposedHelpers.callMethod(tile, "setTileSpec", spec);
            XposedHelpers.callMethod(tile, "setListening", token, true);
            listening = true;
            scheduleClick(spec, tile, token, 0);
        } catch (Throwable t) {
            if (tile != null) destroyTile(tile, token, listening);
            sActiveTempSpecs.remove(spec);
            ReflectCache.logOnce("tile-create:" + spec, "triggerCustomTile err", t);
        }
    }

    private static void scheduleClick(String spec, Object tile, Object token, int attempt) {
        SystemQuickActions.MAIN_HANDLER.postDelayed(() -> {
            if (!isBound(tile) && attempt < MAX_POLL_ATTEMPTS) {
                scheduleClick(spec, tile, token, attempt + 1);
                return;
            }
            try {
                Object qt = XposedHelpers.getObjectField(tile, "mTile");
                if (qt != null && Integer.valueOf(0).equals(XposedHelpers.callMethod(qt, "getState"))) {
                    XposedHelpers.callMethod(qt, "setState", 1);
                }
            } catch (Throwable t) { ReflectCache.logOnce("tile-state:" + spec, "CustomTile state err", t); }
            try { XposedHelpers.callMethod(tile, "click", (Object) null); }
            catch (Throwable t) { ReflectCache.logOnce("tile-click:" + spec, "CustomTile click err", t); }
            SystemQuickActions.MAIN_HANDLER.postDelayed(() -> {
                destroyTile(tile, token, true);
                sActiveTempSpecs.remove(spec);
            }, 2500L);
        }, attempt == 0 ? 220L : 120L);
    }

    private static void destroyTile(Object tile, Object token, boolean stopListening) {
        if (stopListening) {
            try { XposedHelpers.callMethod(tile, "setListening", token, false); }
            catch (Throwable t) { ReflectCache.logOnce("tile-unlisten", "CustomTile unlisten err", t); }
        }
        try { XposedHelpers.callMethod(tile, "destroy"); }
        catch (Throwable t) { ReflectCache.logOnce("tile-destroy", "CustomTile destroy err", t); }
    }

    private static boolean isBound(Object tile) {
        try {
            Object sm = XposedHelpers.getObjectField(tile, "mServiceManager");
            Object lcm = sm != null ? XposedHelpers.getObjectField(sm, "mStateManager") : null;
            if (lcm != null) return XposedHelpers.getBooleanField(lcm, "mBound");
        } catch (Throwable ignored) {}
        try {
            Object qt = XposedHelpers.getObjectField(tile, "mTile");
            if (qt != null) return !Integer.valueOf(0).equals(XposedHelpers.callMethod(qt, "getState"));
        } catch (Throwable ignored) {}
        return true;
    }
}
