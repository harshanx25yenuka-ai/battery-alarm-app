package com.example.batteryalarm;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class PreferencesManager {

    private static final String PREF_NAME = "BatteryAlarmPrefs";
    private static final String KEY_LOW_BATTERY_THRESHOLD = "low_battery_threshold";
    private static final String KEY_FULL_BATTERY_THRESHOLD = "full_battery_threshold";
    private static final String KEY_SERVICE_RUNNING = "service_running";
    private static final String KEY_SMS_ENABLED = "sms_enabled";
    private static final String KEY_SMS_PHONE_NUMBER = "sms_phone_number";
    private static final String KEY_ALARM_VOLUME = "alarm_volume";
    private static final String KEY_SILENT_MODE_ENABLED = "silent_mode_enabled";
    private static final String KEY_BATTERY_HISTORY = "battery_history";
    private static final String KEY_BATTERY_CAPACITY = "battery_capacity";
    private static final String KEY_LAST_CALIBRATION = "last_calibration";
    private static final String KEY_ALARM_STAGE = "alarm_stage";
    private static final String KEY_NOTIFICATION_SENT = "notification_sent";
    private static final String KEY_ALARM_PLAYED = "alarm_played";
    private static final String KEY_SMS_SENT = "sms_sent";
    private static final String KEY_VOICE_ANNOUNCEMENTS_ENABLED = "voice_announcements_enabled";
    private static final String KEY_LAST_ANNOUNCED_LEVEL = "last_announced_level";
    private static final String KEY_LAST_ANNOUNCED_50 = "last_announced_50";
    private static final String KEY_LAST_ANNOUNCED_75 = "last_announced_75";
    private static final String KEY_LAST_ANNOUNCED_90 = "last_announced_90";

    private SharedPreferences sharedPreferences;
    private SharedPreferences.Editor editor;
    private Gson gson;

    public PreferencesManager(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();
        gson = new Gson();
    }

    public void setLowBatteryThreshold(int threshold) {
        editor.putInt(KEY_LOW_BATTERY_THRESHOLD, threshold).apply();
    }

    public int getLowBatteryThreshold() {
        return sharedPreferences.getInt(KEY_LOW_BATTERY_THRESHOLD, 20);
    }

    public void setFullBatteryThreshold(int threshold) {
        editor.putInt(KEY_FULL_BATTERY_THRESHOLD, threshold).apply();
    }

    public int getFullBatteryThreshold() {
        return sharedPreferences.getInt(KEY_FULL_BATTERY_THRESHOLD, 90);
    }

    public void setServiceRunning(boolean isRunning) {
        editor.putBoolean(KEY_SERVICE_RUNNING, isRunning).apply();
    }

    public boolean isServiceRunning() {
        return sharedPreferences.getBoolean(KEY_SERVICE_RUNNING, false);
    }

    public void setSmsEnabled(boolean enabled) {
        editor.putBoolean(KEY_SMS_ENABLED, enabled).apply();
    }

    public boolean isSmsEnabled() {
        return sharedPreferences.getBoolean(KEY_SMS_ENABLED, false);
    }

    public void setSmsPhoneNumber(String phoneNumber) {
        editor.putString(KEY_SMS_PHONE_NUMBER, phoneNumber).apply();
    }

    public String getSmsPhoneNumber() {
        return sharedPreferences.getString(KEY_SMS_PHONE_NUMBER, "");
    }

    public void setAlarmVolume(float volume) {
        editor.putFloat(KEY_ALARM_VOLUME, volume).apply();
    }

    public float getAlarmVolume() {
        return sharedPreferences.getFloat(KEY_ALARM_VOLUME, 1.0f);
    }

    public void setSilentModeEnabled(boolean enabled) {
        editor.putBoolean(KEY_SILENT_MODE_ENABLED, enabled).apply();
    }

    public boolean isSilentModeEnabled() {
        return sharedPreferences.getBoolean(KEY_SILENT_MODE_ENABLED, false);
    }

    public void saveBatteryHistory(List<BatteryDataPoint> history) {
        String json = gson.toJson(history);
        editor.putString(KEY_BATTERY_HISTORY, json).apply();
    }

    public List<BatteryDataPoint> getBatteryHistory() {
        String json = sharedPreferences.getString(KEY_BATTERY_HISTORY, "");
        if (json.isEmpty()) {
            return new ArrayList<>();
        }
        Type type = new TypeToken<ArrayList<BatteryDataPoint>>(){}.getType();
        return gson.fromJson(json, type);
    }

    public void setBatteryCapacity(int capacity) {
        editor.putInt(KEY_BATTERY_CAPACITY, capacity).apply();
    }

    public int getBatteryCapacity() {
        return sharedPreferences.getInt(KEY_BATTERY_CAPACITY, 100);
    }

    public void setLastCalibration(long timestamp) {
        editor.putLong(KEY_LAST_CALIBRATION, timestamp).apply();
    }

    public long getLastCalibration() {
        return sharedPreferences.getLong(KEY_LAST_CALIBRATION, 0);
    }

    public void resetAlarmStages() {
        editor.putInt(KEY_ALARM_STAGE, 0).apply();
        editor.putBoolean(KEY_NOTIFICATION_SENT, false).apply();
        editor.putBoolean(KEY_ALARM_PLAYED, false).apply();
        editor.putBoolean(KEY_SMS_SENT, false).apply();
    }

    public int getAlarmStage() {
        return sharedPreferences.getInt(KEY_ALARM_STAGE, 0);
    }

    public void setAlarmStage(int stage) {
        editor.putInt(KEY_ALARM_STAGE, stage).apply();
    }

    public boolean isNotificationSent() {
        return sharedPreferences.getBoolean(KEY_NOTIFICATION_SENT, false);
    }

    public void setNotificationSent(boolean sent) {
        editor.putBoolean(KEY_NOTIFICATION_SENT, sent).apply();
    }

    public boolean isAlarmPlayed() {
        return sharedPreferences.getBoolean(KEY_ALARM_PLAYED, false);
    }

    public void setAlarmPlayed(boolean played) {
        editor.putBoolean(KEY_ALARM_PLAYED, played).apply();
    }

    public boolean isSmsSent() {
        return sharedPreferences.getBoolean(KEY_SMS_SENT, false);
    }

    public void setSmsSent(boolean sent) {
        editor.putBoolean(KEY_SMS_SENT, sent).apply();
    }

    public void setVoiceAnnouncementsEnabled(boolean enabled) {
        editor.putBoolean(KEY_VOICE_ANNOUNCEMENTS_ENABLED, enabled).apply();
    }

    public boolean isVoiceAnnouncementsEnabled() {
        return sharedPreferences.getBoolean(KEY_VOICE_ANNOUNCEMENTS_ENABLED, true);
    }

    public void setLastAnnouncedLevel(int level) {
        editor.putInt(KEY_LAST_ANNOUNCED_LEVEL, level).apply();
    }

    public int getLastAnnouncedLevel() {
        return sharedPreferences.getInt(KEY_LAST_ANNOUNCED_LEVEL, -1);
    }

    public void setLastAnnounced50(boolean announced) {
        editor.putBoolean(KEY_LAST_ANNOUNCED_50, announced).apply();
    }

    public boolean isLastAnnounced50() {
        return sharedPreferences.getBoolean(KEY_LAST_ANNOUNCED_50, false);
    }

    public void setLastAnnounced75(boolean announced) {
        editor.putBoolean(KEY_LAST_ANNOUNCED_75, announced).apply();
    }

    public boolean isLastAnnounced75() {
        return sharedPreferences.getBoolean(KEY_LAST_ANNOUNCED_75, false);
    }

    public void setLastAnnounced90(boolean announced) {
        editor.putBoolean(KEY_LAST_ANNOUNCED_90, announced).apply();
    }

    public boolean isLastAnnounced90() {
        return sharedPreferences.getBoolean(KEY_LAST_ANNOUNCED_90, false);
    }
}