package dev.s10.rearled;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class NotifLedService extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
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
