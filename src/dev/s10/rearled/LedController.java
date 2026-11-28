package dev.s10.rearled;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.util.List;

public class LedController {
    public static final int SENSOR_IR    = 65571;
    public static final int SENSOR_RED   = 65572;
    public static final int SENSOR_GREEN = 65573;
    public static final int SENSOR_BLUE  = 65574;

    public static final String PREFS_NAME = "s10_rear_led";
    public static final String KEY_NOTIF_ENABLED = "notif_enabled";
    public static final String KEY_REC_TALLY_ENABLED = "rec_tally_enabled";
    public static final String KEY_CHARGING_LED_ENABLED = "charging_led_enabled";
    public static final String KEY_SCREEN_OFF_ONLY = "screen_off_only";
    public static final String KEY_FACE_DOWN_ONLY = "face_down_only";
    public static final String KEY_RESPECT_DND = "respect_dnd";
    public static final String KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled";
    public static final String KEY_QUIET_START_MIN = "quiet_start_min"; // minutes since midnight, default 23*60=1380
    public static final String KEY_QUIET_END_MIN = "quiet_end_min";     // minutes since midnight, default 7*60=420
    public static final String KEY_NOTIF_STYLE = "notif_style"; // "BLINK" or "SOLID"
    public static final String KEY_BLINK_COUNT = "blink_count";
    public static final String KEY_BLINK_ON_MS = "blink_on_ms"; // 200ms - 3000ms
    public static final String KEY_SOLID_SECONDS = "solid_seconds"; // 1s - 15s
    public static final String KEY_DEFAULT_COLOR = "default_color";
    public static final String PREFIX_APP = "app_color_";

    public static final String[] COLORS = {
        "OFF", "RED", "GREEN", "BLUE", "YELLOW", "CYAN", "MAGENTA", "WHITE"
    };

    public static int colorToUiHex(String name) {
        if (name == null) return Color.parseColor("#2B2B2E");
        switch (name) {
            case "RED":     return Color.parseColor("#FF3B30");
            case "GREEN":   return Color.parseColor("#34C759");
            case "BLUE":    return Color.parseColor("#3E91FF");
            case "YELLOW":  return Color.parseColor("#FFD60A");
            case "CYAN":    return Color.parseColor("#32ADE6");
            case "MAGENTA": return Color.parseColor("#FF2D55");
            case "WHITE":   return Color.parseColor("#E5E5EA");
            default:        return Color.parseColor("#2B2B2E");
        }
    }

    public static String colorDisplayName(String name) {
        if (name == null || "OFF".equals(name)) return "Off";
        return name.substring(0, 1).toUpperCase() + name.substring(1).toLowerCase();
    }

    public static void ensureDefaults(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!sp.getBoolean("defaults_init_v2", false)) {
            SharedPreferences.Editor e = sp.edit();
            e.putBoolean("defaults_init_v2", true);
            e.putBoolean(KEY_NOTIF_ENABLED, true);
            e.putBoolean(KEY_SCREEN_OFF_ONLY, true);
            e.putBoolean(KEY_RESPECT_DND, true);
            e.putString(KEY_NOTIF_STYLE, "BLINK");
            e.putInt(KEY_BLINK_COUNT, 4);
            e.putInt(KEY_BLINK_ON_MS, 400);
            e.putInt(KEY_SOLID_SECONDS, 3);
            e.putString(KEY_DEFAULT_COLOR, "OFF");
            String[][] defaultApps = {
                {"com.discord", "BLUE"},
                {"com.whatsapp", "GREEN"},
                {"com.instagram.android", "MAGENTA"},
                {"com.snapchat.android", "YELLOW"},
                {"org.telegram.messenger", "CYAN"},
                {"com.google.android.apps.messaging", "RED"},
                {"com.google.android.gm", "RED"},
                {"network.loki.messenger", "GREEN"},
                {"com.bluebubbles.messaging", "BLUE"}
            };
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            for (String[] pair : defaultApps) {
                if (pm.getLaunchIntentForPackage(pair[0]) != null) {
                    e.putString(PREFIX_APP + pair[0], pair[1]);
                }
            }
            e.apply();
        }
    }

    private static final Handler ledHandler = new Handler(Looper.getMainLooper());
    private static Runnable activeTask = null;
    private static SensorManager activeSm = null;
    private static PowerManager.WakeLock activeWl = null;
    private static boolean tallyRunning = false;

    private static final SensorEventListener notifListener = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent event) {}
        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };

    public static synchronized boolean isTallyRunning() {
        return tallyRunning;
    }

    public static synchronized void startRecTally(Context ctx) {
        if (tallyRunning) return;
        stopNotificationLed();
        final SensorManager sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        final Sensor sRed = sm.getDefaultSensor(SENSOR_RED);
        if (sRed == null) return;

        activeSm = sm;
        tallyRunning = true;
        final boolean[] on = {false};

        activeTask = new Runnable() {
            @Override
            public void run() {
                if (!tallyRunning) return;
                on[0] = !on[0];
                if (on[0]) {
                    sm.registerListener(notifListener, sRed, SensorManager.SENSOR_DELAY_FASTEST);
                } else {
                    sm.unregisterListener(notifListener);
                }
                ledHandler.postDelayed(this, 600);
            }
        };
        ledHandler.post(activeTask);
    }

    public static synchronized void stopRecTally() {
        if (!tallyRunning) return;
        tallyRunning = false;
        stopNotificationLed();
    }

    public interface FaceDownCallback {
        void onResult(boolean isFaceDown);
    }

    /**
     * Zero-idle-battery one-shot check: grabs 1 accelerometer sample (~20-50ms)
     * to see if the phone is lying screen-down (z < -7.0 m/s^2).
     */
    public static void checkFaceDown(Context ctx, FaceDownCallback cb) {
        final SensorManager sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) { cb.onResult(true); return; }
        final Sensor accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accel == null) { cb.onResult(true); return; }

        final boolean[] done = {false};
        final SensorEventListener l = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (done[0]) return;
                done[0] = true;
                sm.unregisterListener(this);
                boolean faceDown = event.values != null && event.values.length >= 3 && event.values[2] < -7.0f;
                cb.onResult(faceDown);
            }
            @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        sm.registerListener(l, accel, SensorManager.SENSOR_DELAY_FASTEST);
        ledHandler.postDelayed(() -> {
            if (!done[0]) {
                done[0] = true;
                sm.unregisterListener(l);
                cb.onResult(false);
            }
        }, 250);
    }

    public static boolean isInQuietHours(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!sp.getBoolean(KEY_QUIET_HOURS_ENABLED, false)) return false;
        int start = sp.getInt(KEY_QUIET_START_MIN, 23 * 60);
        int end = sp.getInt(KEY_QUIET_END_MIN, 7 * 60);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int now = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
        if (start == end) return false;
        if (start < end) {
            return now >= start && now < end;
        } else {
            // Overnight span e.g. 23:00 -> 07:00
            return now >= start || now < end;
        }
    }

    public static synchronized void stopNotificationLed() {
        tallyRunning = false;
        if (activeTask != null) {
            ledHandler.removeCallbacks(activeTask);
            activeTask = null;
        }
        if (activeSm != null) {
            try { activeSm.unregisterListener(notifListener); } catch (Exception ignored) {}
        }
        if (activeWl != null && activeWl.isHeld()) {
            try { activeWl.release(); } catch (Exception ignored) {}
        }
        activeWl = null;
    }

    public static synchronized void triggerNotificationLed(Context ctx, String colorName) {
        if (colorName == null || "OFF".equals(colorName)) return;
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String style = sp.getString(KEY_NOTIF_STYLE, "BLINK");
        if ("SOLID".equals(style)) {
            int secs = Math.max(1, sp.getInt(KEY_SOLID_SECONDS, 3));
            solidColor(ctx, colorName, secs * 1000L);
        } else {
            int blinks = Math.max(1, sp.getInt(KEY_BLINK_COUNT, 4));
            int onMs = Math.max(200, sp.getInt(KEY_BLINK_ON_MS, 400));
            blinkColor(ctx, colorName, blinks, onMs, 220);
        }
    }

    public static synchronized void playPattern(Context ctx, List<PatternStore.Step> steps, int repeatCount) {
        if (steps == null || steps.isEmpty() || repeatCount <= 0) return;
        stopNotificationLed();

        final SensorManager sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        activeSm = sm;

        final Sensor sR = sm.getDefaultSensor(SENSOR_RED);
        final Sensor sG = sm.getDefaultSensor(SENSOR_GREEN);
        final Sensor sB = sm.getDefaultSensor(SENSOR_BLUE);

        long totalMs = 0;
        for (PatternStore.Step st : steps) totalMs += Math.max(100, st.durationMs);
        totalMs *= repeatCount;

        PowerManager pm = (PowerManager) ctx.getApplicationContext().getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            activeWl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "s10rearled:pattern");
            activeWl.acquire(totalMs + 1000L);
        }

        final int totalSteps = steps.size() * repeatCount;
        final int[] idx = {0};

        activeTask = new Runnable() {
            @Override
            public void run() {
                if (idx[0] >= totalSteps) {
                    stopNotificationLed();
                    return;
                }
                PatternStore.Step st = steps.get(idx[0] % steps.size());
                idx[0]++;

                sm.unregisterListener(notifListener);
                String c = st.color;
                if (c != null && !"OFF".equals(c)) {
                    boolean useR = "RED".equals(c) || "YELLOW".equals(c) || "MAGENTA".equals(c) || "WHITE".equals(c);
                    boolean useG = "GREEN".equals(c) || "YELLOW".equals(c) || "CYAN".equals(c) || "WHITE".equals(c);
                    boolean useB = "BLUE".equals(c) || "CYAN".equals(c) || "MAGENTA".equals(c) || "WHITE".equals(c);
                    if (useR && sR != null) sm.registerListener(notifListener, sR, SensorManager.SENSOR_DELAY_FASTEST);
                    if (useG && sG != null) sm.registerListener(notifListener, sG, SensorManager.SENSOR_DELAY_FASTEST);
                    if (useB && sB != null) sm.registerListener(notifListener, sB, SensorManager.SENSOR_DELAY_FASTEST);
                }
                ledHandler.postDelayed(this, Math.max(100, st.durationMs));
            }
        };
        ledHandler.post(activeTask);
    }

    public static synchronized void solidColor(Context ctx, String colorName, long durationMs) {
        if (colorName == null || "OFF".equals(colorName) || durationMs <= 0) return;
        stopNotificationLed();

        final SensorManager sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        activeSm = sm;

        final boolean useR = "RED".equals(colorName) || "YELLOW".equals(colorName) || "MAGENTA".equals(colorName) || "WHITE".equals(colorName);
        final boolean useG = "GREEN".equals(colorName) || "YELLOW".equals(colorName) || "CYAN".equals(colorName) || "WHITE".equals(colorName);
        final boolean useB = "BLUE".equals(colorName) || "CYAN".equals(colorName) || "MAGENTA".equals(colorName) || "WHITE".equals(colorName);

        final Sensor sR = useR ? sm.getDefaultSensor(SENSOR_RED) : null;
        final Sensor sG = useG ? sm.getDefaultSensor(SENSOR_GREEN) : null;
        final Sensor sB = useB ? sm.getDefaultSensor(SENSOR_BLUE) : null;

        PowerManager pm = (PowerManager) ctx.getApplicationContext().getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            activeWl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "s10rearled:solid");
            activeWl.acquire(durationMs + 1000L);
        }

        if (sR != null) sm.registerListener(notifListener, sR, SensorManager.SENSOR_DELAY_FASTEST);
        if (sG != null) sm.registerListener(notifListener, sG, SensorManager.SENSOR_DELAY_FASTEST);
        if (sB != null) sm.registerListener(notifListener, sB, SensorManager.SENSOR_DELAY_FASTEST);

        activeTask = LedController::stopNotificationLed;
        ledHandler.postDelayed(activeTask, durationMs);
    }

    public static synchronized void blinkColor(Context ctx, String colorName, int blinks, int onMs, int offMs) {
        if (colorName == null || "OFF".equals(colorName) || blinks <= 0) return;
        stopNotificationLed();

        final SensorManager sm = (SensorManager) ctx.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        activeSm = sm;

        final boolean useR = "RED".equals(colorName) || "YELLOW".equals(colorName) || "MAGENTA".equals(colorName) || "WHITE".equals(colorName);
        final boolean useG = "GREEN".equals(colorName) || "YELLOW".equals(colorName) || "CYAN".equals(colorName) || "WHITE".equals(colorName);
        final boolean useB = "BLUE".equals(colorName) || "CYAN".equals(colorName) || "MAGENTA".equals(colorName) || "WHITE".equals(colorName);

        final Sensor sR = useR ? sm.getDefaultSensor(SENSOR_RED) : null;
        final Sensor sG = useG ? sm.getDefaultSensor(SENSOR_GREEN) : null;
        final Sensor sB = useB ? sm.getDefaultSensor(SENSOR_BLUE) : null;

        PowerManager pm = (PowerManager) ctx.getApplicationContext().getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            activeWl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "s10rearled:notifblink");
            long maxMs = (long) blinks * (onMs + offMs) + 1000L;
            activeWl.acquire(maxMs);
        }

        final int totalSteps = blinks * 2;
        final int[] step = {0};

        activeTask = new Runnable() {
            @Override
            public void run() {
                if (step[0] >= totalSteps) {
                    stopNotificationLed();
                    return;
                }
                boolean turnOn = (step[0] % 2 == 0);
                step[0]++;
                if (turnOn) {
                    if (sR != null) sm.registerListener(notifListener, sR, SensorManager.SENSOR_DELAY_FASTEST);
                    if (sG != null) sm.registerListener(notifListener, sG, SensorManager.SENSOR_DELAY_FASTEST);
                    if (sB != null) sm.registerListener(notifListener, sB, SensorManager.SENSOR_DELAY_FASTEST);
                    ledHandler.postDelayed(this, onMs);
                } else {
                    sm.unregisterListener(notifListener);
                    ledHandler.postDelayed(this, offMs);
                }
            }
        };
        ledHandler.post(activeTask);
    }
}
