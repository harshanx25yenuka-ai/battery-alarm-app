package com.example.batteryalarm;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Vibrator;
import android.telephony.SmsManager;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.batteryalarm.utils.NotificationHelper;
import com.example.batteryalarm.utils.VoiceAnnouncer;

import java.util.ArrayList;
import java.util.Calendar;

public class BatteryAlarmService extends Service {

    private static final String CHANNEL_ID = "battery_alarm_channel";
    private static final int NOTIFICATION_ID = 1001;

    private MediaPlayer mediaPlayer;
    private Vibrator vibrator;
    private PreferencesManager preferencesManager;
    private boolean isAlarmPlaying = false;
    private boolean hasAlertedLow = false;
    private boolean hasAlertedFull = false;
    private boolean isCurrentlyCharging = false;
    private AudioManager audioManager;
    private int originalVolume = 0;
    private VoiceAnnouncer voiceAnnouncer;
    private Handler alarmHandler;
    private Runnable alarmTimeoutRunnable;

    // Alarm stage timing
    private static final long STAGE2_START = 10000;       // Sound starts after 10 seconds
    private static final long STAGE2_DURATION = 40000;    // Sound plays for 40 seconds
    private static final long STAGE3_START = 50000;       // SMS after 50 seconds total
    private static final long SNOOZE_DELAY = 300000;      // 5 minutes

    private long lowBatteryTriggerTime = 0;
    private boolean isSnoozed = false;
    private boolean hasSentFinalSms = false;
    private boolean isVoicePlayed = false;
    private boolean isSoundPlaying = false;
    private boolean isSmsSent = false;
    private int currentLowBatteryLevel = 0;
    private long snoozeRunnableTime = 0;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int batteryPct = (int) ((level / (float) scale) * 100);

            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL;

            int lowThreshold = preferencesManager.getLowBatteryThreshold();
            int fullThreshold = preferencesManager.getFullBatteryThreshold();

            boolean chargingStateChanged = (isCurrentlyCharging != isCharging);
            isCurrentlyCharging = isCharging;

            // Voice announcements for levels (50%, 75%, 90%)
            if (preferencesManager.isVoiceAnnouncementsEnabled() && voiceAnnouncer != null && voiceAnnouncer.isAvailable()) {
                checkAndAnnounceLevels(batteryPct, isCharging);
            }

            // STOP ALARM IMMEDIATELY if plugged in during ringing
            if (chargingStateChanged && isCharging && isAlarmPlaying) {
                stopAlarmAndRestoreVolume();
                cancelAllAlarmTasks();
                resetLowBatteryAlertState();
                NotificationHelper.showNotification(BatteryAlarmService.this,
                        "Alert Stopped", "Alarm stopped because device is charging", "info");
                return;
            }

            // Reset when charging starts during low battery alert
            if (chargingStateChanged && isCharging && hasAlertedLow) {
                stopAlarmAndRestoreVolume();
                resetLowBatteryAlertState();
                cancelAllAlarmTasks();
                NotificationHelper.showNotification(BatteryAlarmService.this,
                        "Alert Stopped", "Low battery alert stopped because device is charging", "info");
                return;
            }

            // Reset when unplugged after full battery alert
            if (chargingStateChanged && !isCharging && hasAlertedFull) {
                stopAlarmAndRestoreVolume();
                hasAlertedFull = false;
                return;
            }

            // Handle LOW BATTERY alert (when not charging and not snoozed)
            if (!isCharging && batteryPct <= lowThreshold && !isSnoozed) {
                if (!hasAlertedLow) {
                    // First time - start full 3-stage alarm
                    currentLowBatteryLevel = batteryPct;
                    lowBatteryTriggerTime = System.currentTimeMillis();
                    hasAlertedLow = true;
                    hasSentFinalSms = false;
                    isVoicePlayed = false;
                    isSoundPlaying = false;
                    isSmsSent = false;
                    start3StageAlarm(batteryPct);
                } else if (hasAlertedLow && !isAlarmPlaying && !isSnoozed) {
                    // Check if we need to restart (after snooze or interruption)
                    long timeSinceTrigger = System.currentTimeMillis() - lowBatteryTriggerTime;
                    if (timeSinceTrigger > (STAGE3_START + 60000)) {
                        // Reset and start fresh
                        currentLowBatteryLevel = batteryPct;
                        lowBatteryTriggerTime = System.currentTimeMillis();
                        isVoicePlayed = false;
                        isSoundPlaying = false;
                        isSmsSent = false;
                        start3StageAlarm(batteryPct);
                    }
                }
            }
            // Handle SNOOZE retrigger
            else if (!isCharging && isSnoozed && batteryPct <= lowThreshold) {
                long snoozeElapsed = System.currentTimeMillis() - snoozeRunnableTime;
                if (snoozeElapsed >= SNOOZE_DELAY) {
                    // Snooze time expired - restart alarm
                    isSnoozed = false;
                    currentLowBatteryLevel = batteryPct;
                    lowBatteryTriggerTime = System.currentTimeMillis();
                    hasAlertedLow = true;
                    isVoicePlayed = false;
                    isSoundPlaying = false;
                    isSmsSent = false;
                    start3StageAlarm(batteryPct);
                }
            }
            // Handle FULL BATTERY alert
            else if (isCharging && batteryPct >= fullThreshold && !hasAlertedFull) {
                if (preferencesManager.isVoiceAnnouncementsEnabled() && voiceAnnouncer != null && voiceAnnouncer.isAvailable()) {
                    voiceAnnouncer.announceFullBattery(batteryPct);
                }
                triggerFullAlarm("Full Battery Alert!",
                        "Battery charged to " + batteryPct + "%. You can unplug your device.",
                        "full_battery");
                hasAlertedFull = true;
                hasAlertedLow = false;
                isSnoozed = false;
            }
            // Reset when battery is charged above low threshold
            else if (!isCharging && batteryPct > lowThreshold) {
                resetLowBatteryAlertState();
                cancelAllAlarmTasks();
            }
        }
    };

    private void start3StageAlarm(int batteryLevel) {
        if (alarmHandler == null) {
            alarmHandler = new Handler(Looper.getMainLooper());
        }

        // STAGE 1: Voice Announcement (0-10 seconds)
        if (preferencesManager.isVoiceAnnouncementsEnabled() && !isVoicePlayed) {
            if (voiceAnnouncer != null && voiceAnnouncer.isAvailable()) {
                voiceAnnouncer.announceLowBattery(batteryLevel, false);
                isVoicePlayed = true;
                NotificationHelper.showNotification(this,
                        "Stage 1/3 - Voice Alert",
                        "Battery level: " + batteryLevel + "% - Voice announcement playing",
                        "info");
            } else {
                NotificationHelper.showNotification(this,
                        "Voice Alert Failed",
                        "TTS engine not available. Please check your device settings.",
                        "info");
            }
        }

        // STAGE 2: Sound Alarm + Vibration (10-50 seconds)
        alarmHandler.postDelayed(() -> {
            if (hasAlertedLow && !isCurrentlyCharging && !isSnoozed && !isSoundPlaying) {
                boolean shouldRing = true;

                // Check silent mode for night time
                if (preferencesManager.isSilentModeEnabled() && isNightTime()) {
                    shouldRing = false;
                    NotificationHelper.showNotification(BatteryAlarmService.this,
                            "Silent Mode Active",
                            "Alarm silenced due to night time (10 PM - 6 AM)",
                            "info");
                }

                if (shouldRing) {
                    triggerSoundAlarm("🔴 Stage 2/3 - Battery Critical!",
                            "Battery level: " + batteryLevel + "%. Please charge!",
                            "low_battery");
                    isSoundPlaying = true;

                    // Auto stop sound alarm after 40 seconds
                    alarmTimeoutRunnable = () -> {
                        if (isAlarmPlaying) {
                            stopAlarmAndRestoreVolume();
                            isSoundPlaying = false;
                            NotificationHelper.showNotification(BatteryAlarmService.this,
                                    "Alarm Stopped",
                                    "40 seconds completed. Alarm auto-stopped.",
                                    "info");
                        }
                    };
                    alarmHandler.postDelayed(alarmTimeoutRunnable, STAGE2_DURATION);
                }
            }
        }, STAGE2_START);

        // STAGE 3: SMS Alert (50+ seconds - while alarm may still be ringing)
        alarmHandler.postDelayed(() -> {
            if (hasAlertedLow && !isCurrentlyCharging && !isSnoozed && !isSmsSent) {
                if (preferencesManager.isSmsEnabled()) {
                    String message = "⚠️ FINAL WARNING - STAGE 3/3 ⚠️\n\n" +
                            "Battery level is at " + batteryLevel + "%.\n" +
                            "This is the final alert. Please charge your device immediately!\n\n" +
                            "Sent from Battery Alarm App";
                    sendSmsWithMessage(message);
                    isSmsSent = true;
                    hasSentFinalSms = true;

                    NotificationHelper.showNotification(this,
                            "Stage 3/3 - Final SMS Alert",
                            "Final warning SMS sent to saved number while alarm is ringing",
                            "info");
                }
            }
        }, STAGE3_START);
    }

    private void triggerSoundAlarm(String title, String message, String type) {
        NotificationHelper.showNotification(this, title, message, type);
        setVolumeFromPreference();
        playCustomAlarmTone();

        if (vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 800, 400, 800, 400, 800, 400, 800};
            vibrator.vibrate(pattern, 0);
        }

        isAlarmPlaying = true;
    }

    private void triggerFullAlarm(String title, String message, String type) {
        NotificationHelper.showNotification(this, title, message, type);
        setVolumeFromPreference();
        playCustomAlarmTone();

        if (vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 1000, 500, 1000, 500, 1000};
            vibrator.vibrate(pattern, 0);
        }

        isAlarmPlaying = true;

        // Auto stop after 40 seconds for full battery alert
        if (alarmHandler == null) {
            alarmHandler = new Handler(Looper.getMainLooper());
        }
        alarmHandler.postDelayed(() -> {
            if (isAlarmPlaying) {
                stopAlarmAndRestoreVolume();
            }
        }, STAGE2_DURATION);
    }

    private void snoozeAlert() {
        if (hasAlertedLow && !isCurrentlyCharging && !isSnoozed) {
            isSnoozed = true;
            stopAlarmAndRestoreVolume();
            cancelAllAlarmTasks();

            // Reset stage flags
            isVoicePlayed = false;
            isSoundPlaying = false;
            isSmsSent = false;

            NotificationHelper.showNotification(this,
                    "Alert Snoozed",
                    "Next alert in 5 minutes",
                    "info");

            snoozeRunnableTime = System.currentTimeMillis();

            Toast.makeText(this, "🔕 Alert snoozed for 5 minutes", Toast.LENGTH_SHORT).show();
        }
    }

    private void cancelAllAlarmTasks() {
        if (alarmHandler != null) {
            if (alarmTimeoutRunnable != null) {
                alarmHandler.removeCallbacks(alarmTimeoutRunnable);
            }
            alarmHandler.removeCallbacksAndMessages(null);
        }
    }

    private void resetLowBatteryAlertState() {
        hasAlertedLow = false;
        isSnoozed = false;
        hasSentFinalSms = false;
        isVoicePlayed = false;
        isSoundPlaying = false;
        isSmsSent = false;
        lowBatteryTriggerTime = 0;
    }

    private void checkAndAnnounceLevels(int batteryPct, boolean isCharging) {
        if (voiceAnnouncer == null || !voiceAnnouncer.isAvailable()) return;

        if (batteryPct == 50 && !preferencesManager.isLastAnnounced50()) {
            voiceAnnouncer.announceLevel50();
            preferencesManager.setLastAnnounced50(true);
        } else if (batteryPct == 75 && !preferencesManager.isLastAnnounced75()) {
            voiceAnnouncer.announceLevel75();
            preferencesManager.setLastAnnounced75(true);
        } else if (batteryPct == 90 && !preferencesManager.isLastAnnounced90()) {
            voiceAnnouncer.announceLevel90();
            preferencesManager.setLastAnnounced90(true);
        }

        // Reset announcements when charging state changes or level drops
        if (batteryPct < 50) {
            preferencesManager.setLastAnnounced50(false);
        }
        if (batteryPct < 75) {
            preferencesManager.setLastAnnounced75(false);
        }
        if (batteryPct < 90) {
            preferencesManager.setLastAnnounced90(false);
        }
    }

    private void sendSmsWithMessage(String message) {
        String phoneNumber = preferencesManager.getSmsPhoneNumber();
        if (TextUtils.isEmpty(phoneNumber)) return;

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) return;

        try {
            SmsManager smsManager = SmsManager.getDefault();
            ArrayList<String> messageParts = smsManager.divideMessage(message);
            smsManager.sendMultipartTextMessage(phoneNumber, null, messageParts, null, null);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        preferencesManager = new PreferencesManager(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        // Initialize VoiceAnnouncer with ready listener
        voiceAnnouncer = VoiceAnnouncer.getInstance(this);
        voiceAnnouncer.setOnReadyListener(() -> {
            Log.d("BatteryAlarmService", "VoiceAnnouncer is ready");
            if (preferencesManager.isVoiceAnnouncementsEnabled()) {
                voiceAnnouncer.announce("Battery alarm system is active");
            }
        });

        createNotificationChannel();
        registerBatteryReceiver();

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = registerReceiver(null, filter);
        if (batteryStatus != null) {
            int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            isCurrentlyCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL;
        }

        if (audioManager != null) {
            originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        }

        alarmHandler = new Handler(Looper.getMainLooper());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICATION_ID, createNotification());

        // Handle snooze action from notification
        if (intent != null && intent.getAction() != null) {
            if (intent.getAction().equals("ACTION_SNOOZE")) {
                snoozeAlert();
            }
        }

        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Battery Alarm Channel",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Channel for battery alarm notifications");
            channel.setSound(null, null);

            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification createNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent snoozeIntent = new Intent(this, BatteryAlarmService.class);
        snoozeIntent.setAction("ACTION_SNOOZE");
        PendingIntent snoozePendingIntent = PendingIntent.getService(this, 0, snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String serviceStatus = isCurrentlyCharging ? "Monitoring while charging..." : "Monitoring battery level...";
        if (preferencesManager.isSilentModeEnabled() && isNightTime()) {
            serviceStatus += " (Silent Mode Active)";
        }
        if (isSnoozed) {
            serviceStatus += " (Snoozed)";
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Battery Alarm Service")
                .setContentText(serviceStatus)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pendingIntent)
                .setOngoing(true);

        if (hasAlertedLow && !isSnoozed && !isCurrentlyCharging) {
            builder.addAction(android.R.drawable.ic_menu_recent_history, "Snooze (5min)", snoozePendingIntent);
        }

        return builder.build();
    }

    private boolean isNightTime() {
        Calendar now = Calendar.getInstance();
        int hour = now.get(Calendar.HOUR_OF_DAY);
        return hour >= 22 || hour < 6;
    }

    private void setVolumeFromPreference() {
        float volume = preferencesManager.getAlarmVolume();
        if (originalVolume == 0 && audioManager != null) {
            originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        }

        try {
            if (audioManager != null) {
                int maxAlarmVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                int targetAlarmVolume = (int) (maxAlarmVolume * volume);
                int maxMusicVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int targetMusicVolume = (int) (maxMusicVolume * volume);

                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetAlarmVolume, 0);
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetMusicVolume, 0);
                audioManager.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            }
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    private void playCustomAlarmTone() {
        try {
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
            }

            Uri alarmUri = Uri.parse("android.resource://" + getPackageName() + "/raw/alarmtone");
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(this, alarmUri);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                mediaPlayer.setAudioAttributes(audioAttributes);
            } else {
                mediaPlayer.setAudioStreamType(AudioManager.STREAM_ALARM);
            }

            mediaPlayer.prepare();
            mediaPlayer.setLooping(true);
            float volume = preferencesManager.getAlarmVolume();
            mediaPlayer.setVolume(volume, volume);
            mediaPlayer.start();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void restoreOriginalVolume() {
        try {
            if (audioManager != null && originalVolume > 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0);
            }
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    private void stopAlarmAndRestoreVolume() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
                mediaPlayer.release();
            } catch (Exception e) {
                e.printStackTrace();
            }
            mediaPlayer = null;
        }

        if (vibrator != null) {
            vibrator.cancel();
        }

        restoreOriginalVolume();
        isAlarmPlaying = false;
    }

    private void registerBatteryReceiver() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, filter);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (voiceAnnouncer != null) {
            voiceAnnouncer.shutdown();
        }
        if (alarmHandler != null) {
            alarmHandler.removeCallbacksAndMessages(null);
        }
        stopAlarmAndRestoreVolume();
        try {
            unregisterReceiver(batteryReceiver);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}