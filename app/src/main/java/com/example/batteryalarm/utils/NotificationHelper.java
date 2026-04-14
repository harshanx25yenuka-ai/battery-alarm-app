package com.example.batteryalarm.utils;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;
import androidx.core.app.NotificationCompat;
import com.example.batteryalarm.MainActivity;
import com.example.batteryalarm.R;

public class NotificationHelper {

    private static final String CHANNEL_ID = "battery_alarm_channel";
    private static final String CHANNEL_NAME = "Battery Alarms";
    private static final int NOTIFICATION_ID = 2001;

    public static void showNotification(Context context, String title, String message) {
        showNotification(context, title, message, "alert");
    }

    public static void showNotification(Context context, String title, String message, String type) {
        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Channel for battery alarm notifications");
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 1000, 500, 1000});
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            notificationManager.createNotificationChannel(channel);
        }

        RemoteViews notificationLayout = new RemoteViews(context.getPackageName(), R.layout.notification_layout);

        notificationLayout.setTextViewText(R.id.tvNotificationTitle, title);
        notificationLayout.setTextViewText(R.id.tvNotificationMessage, message);
        notificationLayout.setTextViewText(R.id.tvNotificationTime, "Just now");

        if ("full_battery".equals(type)) {
            notificationLayout.setImageViewResource(R.id.ivNotificationIcon, R.drawable.ic_battery_full);
        } else if ("low_battery".equals(type)) {
            notificationLayout.setImageViewResource(R.id.ivNotificationIcon, R.drawable.ic_battery_low);
        } else if ("info".equals(type)) {
            notificationLayout.setImageViewResource(R.id.ivNotificationIcon, android.R.drawable.ic_dialog_info);
        } else {
            notificationLayout.setImageViewResource(R.id.ivNotificationIcon, R.drawable.ic_battery_alert);
        }

        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent dismissIntent = new Intent(context, NotificationDismissReceiver.class);
        PendingIntent dismissPendingIntent = PendingIntent.getBroadcast(context, 0, dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        notificationLayout.setOnClickPendingIntent(R.id.btnDismiss, dismissPendingIntent);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContent(notificationLayout)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(pendingIntent, true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC);

        notificationManager.notify(NOTIFICATION_ID, builder.build());
    }

    public static void cancelNotification(Context context) {
        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancel(NOTIFICATION_ID);
    }

    public static class NotificationDismissReceiver extends android.content.BroadcastReceiver {
        @Override
        public void onReceive(Context context, android.content.Intent intent) {
            cancelNotification(context);
        }
    }
}