package dev.s10.rearled;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NotifLedService extends NotificationListenerService {

    private CameraManager cameraManager;
    private AudioManager audioManager;
    private SharedPreferences prefs;
    private final Set<String> busyCameras = new HashSet<>();
    private boolean micRecording = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final CameraManager.AvailabilityCallback camCallback = new CameraManager.AvailabilityCallback() {
        @Override
        public void onCameraAvailable(String cameraId) {
            busyCameras.remove(cameraId);
            evaluateRecTally();
        }

        @Override
        public void onCameraUnavailable(String cameraId) {
            busyCameras.add(cameraId);
            evaluateRecTally();
        }
    };

    private final AudioManager.AudioRecordingCallback audioCallback = new AudioManager.AudioRecordingCallback() {
        @Override
        public void onRecordingConfigChanged(List<AudioRecordingConfiguration> configs) {
            micRecording = (configs != null && !configs.isEmpty());
            evaluateRecTally();
        }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener = (sp, key) -> {
        if (LedController.KEY_REC_TALLY_ENABLED.equals(key)) {
            evaluateRecTally();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        LedController.ensureDefaults(this);
        prefs = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(prefListener);

        cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager != null) {
            try {
                cameraManager.registerAvailabilityCallback(camCallback, mainHandler);
            } catch (Exception ignored) {}
        }

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            try {
                List<AudioRecordingConfiguration> init = audioManager.getActiveRecordingConfigurations();
                micRecording = (init != null && !init.isEmpty());
                audioManager.registerAudioRecordingCallback(audioCallback, mainHandler);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onDestroy() {
        LedController.stopRecTally();
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
        if (cameraManager != null) {
            try { cameraManager.unregisterAvailabilityCallback(camCallback); } catch (Exception ignored) {}
        }
        if (audioManager != null) {
            try { audioManager.unregisterAudioRecordingCallback(audioCallback); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    private void evaluateRecTally() {
        boolean enabled = prefs != null && prefs.getBoolean(LedController.KEY_REC_TALLY_ENABLED, false);
        boolean isFilming = !busyCameras.isEmpty() && micRecording;
        if (enabled && isFilming) {
            LedController.startRecTally(this);
        } else {
            LedController.stopRecTally();
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        // Don't interrupt active REC tally light
        if (LedController.isTallyRunning()) return;
        if (sbn.isOngoing()) return;
        Notification n = sbn.getNotification();
        if (n != null && (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        LedController.ensureDefaults(this);
        SharedPreferences sp = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);
        if (!sp.getBoolean(LedController.KEY_NOTIF_ENABLED, true)) return;

        boolean respectDnd = sp.getBoolean(LedController.KEY_RESPECT_DND, true);
        if (respectDnd) {
            int filter = getCurrentInterruptionFilter();
            if (filter != INTERRUPTION_FILTER_ALL && filter != INTERRUPTION_FILTER_UNKNOWN) {
                return;
            }
        }

        boolean screenOffOnly = sp.getBoolean(LedController.KEY_SCREEN_OFF_ONLY, true);
        if (screenOffOnly) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isInteractive()) return;
        }

        String pkg = sbn.getPackageName();
        String defaultColor = sp.getString(LedController.KEY_DEFAULT_COLOR, "OFF");
        String color = sp.getString(LedController.PREFIX_APP + pkg, defaultColor);
        if (color == null || "OFF".equals(color)) return;

        LedController.triggerNotificationLed(this, color);
    }
}
