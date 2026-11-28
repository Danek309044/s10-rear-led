package dev.s10.rearled;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class ManualLedNotifier {
    public static final String CHANNEL_ID = "rear_led_active";
    public static final int NOTIF_ID = 7001;
    public static final String ACTION_TURN_OFF = "dev.s10.rearled.ACTION_TURN_OFF_MANUAL";

    private static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "Active Rear LED", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Shown while the rear sensor LED is manually turned on");
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    public static void update(Context ctx, boolean r, boolean g, boolean b, boolean ir, String mode) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        boolean anyOn = r || g || b || ir || (mode != null && !"NONE".equals(mode));
        if (!anyOn) {
            nm.cancel(NOTIF_ID);
            return;
        }

        ensureChannel(ctx);

        StringBuilder desc = new StringBuilder();
        if (mode != null && !"NONE".equals(mode)) {
            String m = mode.substring(0, 1).toUpperCase() + mode.substring(1).toLowerCase();
            desc.append("Effect active: ").append(m);
        } else {
            if (r) desc.append("Red, ");
            if (g) desc.append("Green, ");
            if (b) desc.append("Blue, ");
            if (ir) desc.append("IR, ");
            if (desc.length() >= 2) desc.setLength(desc.length() - 2);
            desc.append(" LED on");
        }

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 1, openIntent, piFlags);

        Intent offIntent = new Intent(ACTION_TURN_OFF);
        offIntent.setPackage(ctx.getPackageName());
        PendingIntent offPi = PendingIntent.getBroadcast(ctx, 2, offIntent, piFlags);

        Notification.Builder builder = (Build.VERSION.SDK_INT >= 26)
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);

        Notification notif = builder
                .setSmallIcon(R.drawable.ic_notif_led)
                .setContentTitle("Rear LED is on")
                .setContentText(desc.toString())
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(null, "Turn off", offPi).build())
                .build();

        nm.notify(NOTIF_ID, notif);
    }

    public static void clear(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIF_ID);
    }
}
