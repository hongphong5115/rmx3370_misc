package com.realme.xposed;

import android.media.AudioAttributes;
import android.media.AudioManager;
import de.robv.android.xposed.XC_MethodHook;
import com.realme.config.ConfigData;
import com.realme.xposed.common.ReflectCache;
import com.realme.xposed.server.ServerEnv;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Stack;

/** Multi-app concurrent audio playback & anti-notification ducking/stuck-volume fix. */
public final class MultiAudioHook {

    private static volatile ConfigData sConfig = new ConfigData();
    private static volatile Object sMediaFocusControl, sPlaybackActivityMonitor;

    private static volatile Field sMfcAudioFocusLockField, sMfcMultiEnabledField;
    private static volatile Field sMfcFocusStackField, sMfcMultiListField;
    private static volatile Method sMfcCanReassignMethod, sMfcRestoreVShapedMethod;
    private static volatile Method sMfcGetMultiEnabledMethod, sMfcUpdateMultiFocusMethod;

    private static volatile Field sFrClientIdField, sFrAttributesField;
    private static volatile Field sFrFocusLossReceivedField, sFrFocusGainRequestField;
    private static volatile Method sFrHandleFocusGainMethod;

    private static volatile Field sPamPlayerLockField, sPamDuckingMgrField, sPamPlayersField, sDmDuckersField;
    private static volatile Method sDmUnduckUidMethod;

    private MultiAudioHook() {}

    public static void onSystemReady(ConfigData cfg) {
        if (cfg != null) sConfig = cfg;
        applyNativeSetting(sConfig.multiAppAudioEnabled);
        if (sConfig.multiAppAudioEnabled) restoreAllMultiFocusAndUnduck();
    }

    public static void onConfigUpdated(ConfigData cfg) {
        if (cfg == null) return;
        boolean changed = cfg.multiAppAudioEnabled != sConfig.multiAppAudioEnabled;
        sConfig = cfg;
        if (changed) {
            applyNativeSetting(cfg.multiAppAudioEnabled);
            if (cfg.multiAppAudioEnabled) restoreAllMultiFocusAndUnduck();
        }
    }

    public static void init(ClassLoader cl) {
        Class<?> frCls = ReflectCache.findClass(cl, "com.android.server.audio.FocusRequester");
        initMediaFocusControl(cl, frCls);
        initFocusRequester(frCls);
        initPlaybackActivityMonitor(cl, frCls);
    }

    private static void initMediaFocusControl(ClassLoader cl, Class<?> frCls) {
        Class<?> mfcCls = ReflectCache.findClass(cl, "com.android.server.audio.MediaFocusControl");
        if (mfcCls == null) return;
        sMfcAudioFocusLockField = ReflectCache.findField(mfcCls, "mAudioFocusLock");
        sMfcMultiEnabledField = ReflectCache.findField(mfcCls, "mMultiAudioFocusEnabled");
        sMfcFocusStackField = ReflectCache.findField(mfcCls, "mFocusStack");
        sMfcMultiListField = ReflectCache.findField(mfcCls, "mMultiAudioFocusList");
        sMfcCanReassignMethod = ReflectCache.findMethod(mfcCls, "canReassignAudioFocus");
        if (frCls != null) sMfcRestoreVShapedMethod = ReflectCache.findMethod(mfcCls, "restoreVShapedPlayers", frCls);
        sMfcGetMultiEnabledMethod = ReflectCache.findMethod(mfcCls, "getMultiAudioFocusEnabled");
        sMfcUpdateMultiFocusMethod = ReflectCache.findMethod(mfcCls, "updateMultiAudioFocus", boolean.class);

        ReflectCache.hookAllCtors(mfcCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                sMediaFocusControl = param.thisObject;
                if (sConfig.multiAppAudioEnabled) applyNativeSetting(true);
            }
        });
        ReflectCache.hook(mfcCls, "notifyTopOfAudioFocusStack", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                sMediaFocusControl = param.thisObject;
                if (sConfig.multiAppAudioEnabled) restoreMultiAudioFocusListLocked(param.thisObject);
            }
        });
    }

    private static void initFocusRequester(Class<?> frCls) {
        if (frCls == null) return;
        sFrClientIdField = ReflectCache.findField(frCls, "mClientId");
        sFrAttributesField = ReflectCache.findField(frCls, "mAttributes");
        sFrFocusLossReceivedField = ReflectCache.findField(frCls, "mFocusLossReceived");
        sFrFocusGainRequestField = ReflectCache.findField(frCls, "mFocusGainRequest");
        sFrHandleFocusGainMethod = ReflectCache.findMethod(frCls, "handleFocusGain", int.class);

        ReflectCache.hook(frCls, "handleFocusLossFromGain", int.class, frCls, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!sConfig.multiAppAudioEnabled) return;
                int gain = (Integer) param.args[0];
                if (shouldBlockFocusLossOrDuck(param.thisObject, param.args[1], gain,
                        gain == AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)) {
                    param.setResult(Boolean.FALSE);
                }
            }
        });
        ReflectCache.hook(frCls, "handleFocusLoss", int.class, frCls, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!sConfig.multiAppAudioEnabled) return;
                int loss = (Integer) param.args[0];
                if (shouldBlockFocusLossOrDuck(param.thisObject, param.args[1], loss,
                        loss == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)) {
                    param.setResult(null);
                }
            }
        });
    }

    private static void initPlaybackActivityMonitor(ClassLoader cl, Class<?> frCls) {
        Class<?> pamCls = ReflectCache.findClass(cl, "com.android.server.audio.PlaybackActivityMonitor");
        if (pamCls == null || frCls == null) return;
        sPamPlayerLockField = ReflectCache.findField(pamCls, "mPlayerLock");
        sPamDuckingMgrField = ReflectCache.findField(pamCls, "mDuckingManager");
        sPamPlayersField = ReflectCache.findField(pamCls, "mPlayers");
        Class<?> dmCls = ReflectCache.findClassOptional(cl, "com.android.server.audio.PlaybackActivityMonitor$DuckingManager");
        if (dmCls != null) {
            sDmDuckersField = ReflectCache.findFieldOptional(dmCls, "mDuckers");
            sDmUnduckUidMethod = ReflectCache.findMethodOptional(dmCls, "unduckUid", int.class, HashMap.class);
        }

        ReflectCache.hookAllCtors(pamCls, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) { sPlaybackActivityMonitor = param.thisObject; }
        });
        ReflectCache.hook(pamCls, "duckPlayers", frCls, frCls, boolean.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (sConfig.multiAppAudioEnabled
                        && shouldBlockFocusLossOrDuck(param.args[1], param.args[0],
                                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, true)) {
                    param.setResult(Boolean.TRUE);
                }
            }
        });
        ReflectCache.hook(pamCls, "fadeOutPlayers", frCls, frCls, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (sConfig.multiAppAudioEnabled
                        && shouldBlockFocusLossOrDuck(param.args[1], param.args[0],
                                AudioManager.AUDIOFOCUS_LOSS, false)) {
                    param.setResult(Boolean.TRUE);
                }
            }
        });
    }

    /** Blocks media/notification focus loss while preserving calls, alarms, and full ringtones. */
    private static boolean shouldBlockAudioFocusLoss(
            String loserClientId, String winnerClientId, int winnerUsage, int focusChange, boolean isDucking) {
        if (winnerClientId == null || winnerClientId.isEmpty()
                || "AudioFocus_For_Phone_Ring_And_Calls".equals(winnerClientId)) return false;
        if (loserClientId != null && !loserClientId.isEmpty() && loserClientId.equals(winnerClientId)) return false;
        if (winnerUsage == AudioAttributes.USAGE_VOICE_COMMUNICATION
                || winnerUsage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
                || winnerUsage == AudioAttributes.USAGE_ALARM) return false;
        if (winnerUsage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE) {
            return isDucking || focusChange == AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                    || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK;
        }
        return true;
    }

    private static boolean shouldBlockFocusLossOrDuck(Object loser, Object winner, int focusChange, boolean isDucking) {
        if (loser == null || winner == null) return false;
        AudioAttributes aa = readAudioAttributes(winner);
        return aa != null && shouldBlockAudioFocusLoss(readClientId(loser), readClientId(winner), aa.getUsage(), focusChange, isDucking);
    }

    private static String readClientId(Object fr) {
        Object raw = ReflectCache.getObject(sFrClientIdField, fr);
        return (raw instanceof String) ? (String) raw : null;
    }

    private static AudioAttributes readAudioAttributes(Object fr) {
        Object raw = ReflectCache.getObject(sFrAttributesField, fr);
        return (raw instanceof AudioAttributes) ? (AudioAttributes) raw : null;
    }

    @SuppressWarnings("unchecked")
    private static void restoreMultiAudioFocusListLocked(Object mfc) {
        if (mfc == null || !ReflectCache.getBoolean(sMfcMultiEnabledField, mfc, false)
                || !Boolean.TRUE.equals(ReflectCache.invoke(sMfcCanReassignMethod, mfc))) return;
        Object stackObj = ReflectCache.getObject(sMfcFocusStackField, mfc);
        Stack<Object> focusStack = (stackObj instanceof Stack<?>) ? (Stack<Object>) stackObj : null;
        if (hasActiveAllowedInterrupter(focusStack)) return;
        Object multiObj = ReflectCache.getObject(sMfcMultiListField, mfc);
        if (multiObj instanceof List<?>) {
            for (Object fr : (List<Object>) multiObj) restoreFocusRequesterLocked(mfc, fr);
        }
        if (focusStack != null) {
            for (Object fr : focusStack) restoreFocusRequesterLocked(mfc, fr);
        }
        unduckAllStuckPlayers();
    }

    private static void restoreFocusRequesterLocked(Object mfc, Object fr) {
        if (mfc == null || fr == null) return;
        if (ReflectCache.getInt(sFrFocusLossReceivedField, fr, 0) != 0) {
            ReflectCache.invoke(sFrHandleFocusGainMethod, fr, AudioManager.AUDIOFOCUS_GAIN);
        } else {
            ReflectCache.invoke(sMfcRestoreVShapedMethod, mfc, fr);
        }
    }

    private static boolean hasActiveAllowedInterrupter(Stack<Object> focusStack) {
        if (focusStack == null || focusStack.isEmpty()) return false;
        if (sFrClientIdField == null || sFrAttributesField == null || sFrFocusGainRequestField == null) return true;
        for (Object fr : focusStack) {
            if (fr == null) continue;
            AudioAttributes aa = readAudioAttributes(fr);
            int gainReq = ReflectCache.getInt(sFrFocusGainRequestField, fr, 0);
            int usage = aa != null ? aa.getUsage() : AudioAttributes.USAGE_UNKNOWN;
            if (!shouldBlockAudioFocusLoss("probe_media_client", readClientId(fr), usage, gainReq,
                    gainReq == AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)) {
                return true;
            }
        }
        return false;
    }

    private static void restoreAllMultiFocusAndUnduck() {
        Object mfc = sMediaFocusControl;
        Object lock = mfc != null ? ReflectCache.getStaticObject(sMfcAudioFocusLockField) : null;
        if (lock != null) synchronized (lock) { restoreMultiAudioFocusListLocked(mfc); }
    }

    @SuppressWarnings("unchecked")
    private static void unduckAllStuckPlayers() {
        Object pam = sPlaybackActivityMonitor;
        if (pam == null) return;
        Object lock = ReflectCache.getObject(sPamPlayerLockField, pam);
        Object dm = ReflectCache.getObject(sPamDuckingMgrField, pam);
        Object players = ReflectCache.getObject(sPamPlayersField, pam);
        if (lock == null || dm == null || players == null) return;
        if (sDmDuckersField == null) sDmDuckersField = ReflectCache.findField(dm.getClass(), "mDuckers");
        if (sDmUnduckUidMethod == null) sDmUnduckUidMethod = ReflectCache.findMethod(dm.getClass(), "unduckUid", int.class, players.getClass());
        synchronized (lock) {
            Object raw = ReflectCache.getObject(sDmDuckersField, dm);
            if (!(raw instanceof HashMap<?, ?>)) return;
            for (Integer uid : ((HashMap<Integer, Object>) raw).keySet().toArray(new Integer[0])) {
                if (uid != null) ReflectCache.invoke(sDmUnduckUidMethod, dm, uid.intValue(), players);
            }
        }
    }

    private static void applyNativeSetting(boolean enabled) {
        Object mfc = sMediaFocusControl;
        if (mfc == null) return;
        ServerEnv.withClearedIdentity(() -> {
            Object lock = ReflectCache.getStaticObject(sMfcAudioFocusLockField);
            Runnable r = () -> {
                Object cur = ReflectCache.invoke(sMfcGetMultiEnabledMethod, mfc);
                if (!(cur instanceof Boolean) || (Boolean) cur != enabled) {
                    ReflectCache.invoke(sMfcUpdateMultiFocusMethod, mfc, enabled);
                }
            };
            if (lock != null) synchronized (lock) { r.run(); } else r.run();
        });
    }
}
