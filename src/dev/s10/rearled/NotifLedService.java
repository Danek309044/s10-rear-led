package dev.s10.rearled;

import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.os.BatteryManager;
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
    private boolean isCharging = false;
    private int batteryPct = 50;
    private boolean notified80ThisCharge = false;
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

    private final BroadcastReceiver powerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String act = intent.getAction();
            boolean wasCharging = isCharging;
            int prevPct = batteryPct;

            if (Intent.ACTION_BATTERY_CHANGED.equals(act)) {
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL);
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale;
            } else if (Intent.ACTION_POWER_CONNECTED.equals(act)) {
                isCharging = true;
            } else if (Intent.ACTION_POWER_DISCONNECTED.equals(act)) {
                isCharging = false;
                notified80ThisCharge = false;
            }

            if (!wasCharging && isCharging) {
                notified80ThisCharge = (batteryPct >= 85);
                triggerChargingGlow(batteryPct < 15 ? "RED" : (batteryPct >= 85 ? "GREEN" : "YELLOW"));
            } else if (isCharging && !notified80ThisCharge && prevPct < 85 && batteryPct >= 85) {
                notified80ThisCharge = true;
                triggerChargingGlow("GREEN");
            }
        }
    };

    private void triggerChargingGlow(String color) {
        if (prefs == null || !prefs.getBoolean(LedController.KEY_CHARGING_LED_ENABLED, false)) return;
        if (LedController.isTallyRunning()) return;
        if (LedController.isInQuietHours(this)) return;
        boolean respectDnd = prefs.getBoolean(LedController.KEY_RESPECT_DND, true);
        if (respectDnd) {
            int filter = getCurrentInterruptionFilter();
            if (filter != INTERRUPTION_FILTER_ALL && filter != INTERRUPTION_FILTER_UNKNOWN) return;
        }
        LedController.solidColor(this, color, 3000);
    }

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
            try { cameraManager.registerAvailabilityCallback(camCallback, mainHandler); } catch (Exception ignored) {}
        }

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            try {
                List<AudioRecordingConfiguration> init = audioManager.getActiveRecordingConfigurations();
                micRecording = (init != null && !init.isEmpty());
                audioManager.registerAudioRecordingCallback(audioCallback, mainHandler);
            } catch (Exception ignored) {}
        }

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_BATTERY_CHANGED);
        pf.addAction(Intent.ACTION_POWER_CONNECTED);
        pf.addAction(Intent.ACTION_POWER_DISCONNECTED);
        Intent sticky = registerReceiver(powerReceiver, pf);
        if (sticky != null) {
            int status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL);
            int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale;
            notified80ThisCharge = (batteryPct >= 85);
        }
    }

    @Override
    public void onDestroy() {
        LedController.stopRecTally();
        try { unregisterReceiver(powerReceiver); } catch (Exception ignored) {}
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

    private static final Set<String> IGNORED_SYSTEM_PKGS = new HashSet<>();
    static {
        IGNORED_SYSTEM_PKGS.add("android");
        IGNORED_SYSTEM_PKGS.add("com.android.systemui");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.app.smartcapture");
        IGNORED_SYSTEM_PKGS.add("com.android.providers.downloads");
        IGNORED_SYSTEM_PKGS.add("com.android.vending");
        IGNORED_SYSTEM_PKGS.add("com.sec.android.app.samsungapps");
        IGNORED_SYSTEM_PKGS.add("com.google.android.gms");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.lool");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.forest");
        IGNORED_SYSTEM_PKGS.add("com.sec.android.app.myfiles");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.app.aodservice");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.mdx");
        IGNORED_SYSTEM_PKGS.add("com.samsung.android.mdx.quickboard");
        IGNORED_SYSTEM_PKGS.add("dev.s10.rearled");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        if (LedController.isTallyRunning()) return;
        Notification n = sbn.getNotification();
        String pkg = sbn.getPackageName();

        boolean isCall = (n != null && Notification.CATEGORY_CALL.equals(n.category))
                || "com.samsung.android.incallui".equals(pkg);
        if (sbn.isOngoing() && !isCall) return;
        if (n != null && (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        if (IGNORED_SYSTEM_PKGS.contains(pkg)) return;
        if (n != null && !isCall) {
            String cat = n.category;
            if (Notification.CATEGORY_SYSTEM.equals(cat)
                    || Notification.CATEGORY_SERVICE.equals(cat)
                    || Notification.CATEGORY_PROGRESS.equals(cat)
                    || Notification.CATEGORY_TRANSPORT.equals(cat)) {
                return;
            }
        }

        LedController.ensureDefaults(this);
        SharedPreferences sp = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);
        if (!sp.getBoolean(LedController.KEY_NOTIF_ENABLED, true)) return;

        String title = "";
        String text = "";
        if (n != null && n.extras != null) {
            CharSequence ct = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence cx = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            CharSequence cbig = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (ct != null) title = ct.toString();
            if (cbig != null) text = cbig.toString();
            else if (cx != null) text = cx.toString();
        }

        final PatternStore.Rule matched = PatternStore.findMatchingRule(this, pkg, title, text);
        boolean bypassQuiet = (matched != null && matched.bypassDnd);

        if (!bypassQuiet) {
            if (LedController.isInQuietHours(this)) return;
            boolean respectDnd = sp.getBoolean(LedController.KEY_RESPECT_DND, true);
            if (respectDnd) {
                int filter = getCurrentInterruptionFilter();
                if (filter != INTERRUPTION_FILTER_ALL && filter != INTERRUPTION_FILTER_UNKNOWN) {
                    return;
                }
            }
        }

        boolean screenOffOnly = sp.getBoolean(LedController.KEY_SCREEN_OFF_ONLY, true);
        if (screenOffOnly) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isInteractive()) return;
        }

        final String fallbackColor = sp.getString(LedController.PREFIX_APP + pkg,
                sp.getString(LedController.KEY_DEFAULT_COLOR, "OFF"));

        if (matched == null && (fallbackColor == null || "OFF".equals(fallbackColor))) return;

        Runnable fireLed = () -> {
            if (matched != null) {
                LedController.playPattern(NotifLedService.this, matched.steps, matched.repeatCount);
            } else {
                LedController.triggerNotificationLed(NotifLedService.this, fallbackColor);
            }
        };

        boolean faceDownOnly = sp.getBoolean(LedController.KEY_FACE_DOWN_ONLY, false);
        if (faceDownOnly) {
            LedController.checkFaceDown(this, isDown -> {
                if (isDown) fireLed.run();
            });
        } else {
            fireLed.run();
        }
    }
}
