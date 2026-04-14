package com.example.batteryalarm;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.telephony.SmsManager;
import android.text.TextUtils;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.batteryalarm.utils.VoiceAnnouncer;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.slider.Slider;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;

public class SettingsActivity extends AppCompatActivity {

    private SwitchMaterial switchSilentMode, switchVoiceAnnouncements, switchSms, switchAlarmService;
    private Slider sliderVolume;
    private EditText etPhoneNumber;
    private Button btnSaveNumber, btnTestSms, btnTestVoice, btnTestSound, btnTestVibration, btnAboutView;
    private TextView tvSmsStatus, tvAlarmServiceStatus, tvVolumeValue;
    private MaterialCardView cardForeground, cardSound, cardAlert, cardSms;
    private Animation cardAnimation, fadeAnimation;
    private PreferencesManager preferencesManager;
    private VoiceAnnouncer voiceAnnouncer;
    private MediaPlayer testMediaPlayer;

    private static final int SMS_PERMISSION_CODE = 1002;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        preferencesManager = new PreferencesManager(this);
        voiceAnnouncer = VoiceAnnouncer.getInstance(this);

        // Wait for voice announcer to be ready
        voiceAnnouncer.setOnReadyListener(() -> {
            runOnUiThread(() -> {
                // Voice engine is ready
            });
        });

        setupToolbar();
        initViews();
        loadAnimations();
        loadSettings();
        setupListeners();
        checkSmsPermission();
        updateAlarmServiceStatus();
        animateCardsIn();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Settings");
        }
        toolbar.setNavigationOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
    }

    private void initViews() {
        switchSilentMode = findViewById(R.id.switchSilentMode);
        switchVoiceAnnouncements = findViewById(R.id.switchVoiceAnnouncements);
        switchSms = findViewById(R.id.switchSms);
        switchAlarmService = findViewById(R.id.switchAlarmService);
        sliderVolume = findViewById(R.id.sliderVolume);
        etPhoneNumber = findViewById(R.id.etPhoneNumber);
        btnSaveNumber = findViewById(R.id.btnSaveNumber);
        btnTestSms = findViewById(R.id.btnTestSms);
        btnTestVoice = findViewById(R.id.btnTestVoice);
        btnTestSound = findViewById(R.id.btnTestSound);
        btnTestVibration = findViewById(R.id.btnTestVibration);
        btnAboutView = findViewById(R.id.btnAboutView);
        tvSmsStatus = findViewById(R.id.tvSmsStatus);
        tvAlarmServiceStatus = findViewById(R.id.tvAlarmServiceStatus);
        tvVolumeValue = findViewById(R.id.tvVolumeValue);
        cardForeground = findViewById(R.id.cardForeground);
        cardSound = findViewById(R.id.cardSound);
        cardAlert = findViewById(R.id.cardAlert);
        cardSms = findViewById(R.id.cardSms);
    }

    private void loadAnimations() {
        cardAnimation = AnimationUtils.loadAnimation(this, R.anim.card_swipe_up);
        fadeAnimation = AnimationUtils.loadAnimation(this, R.anim.fade_in);
    }

    private void animateCardsIn() {
        MaterialCardView[] cards = {cardForeground, cardSound, cardAlert, cardSms};
        long delay = 100;
        for (MaterialCardView card : cards) {
            if (card != null) {
                card.setAlpha(0f);
                card.setTranslationY(50f);
                card.animate().alpha(1f).translationY(0f).setDuration(400).setStartDelay(delay).start();
                delay += 100;
            }
        }
    }

    private void loadSettings() {
        switchSilentMode.setChecked(preferencesManager.isSilentModeEnabled());
        switchVoiceAnnouncements.setChecked(preferencesManager.isVoiceAnnouncementsEnabled());
        switchSms.setChecked(preferencesManager.isSmsEnabled());
        switchAlarmService.setChecked(preferencesManager.isServiceRunning());

        float volumePercent = preferencesManager.getAlarmVolume() * 100;
        sliderVolume.setValue(volumePercent);
        tvVolumeValue.setText(String.format("Volume: %.0f%%", volumePercent));
        etPhoneNumber.setText(preferencesManager.getSmsPhoneNumber());

        updateSmsUiState();
    }

    private void updateAlarmServiceStatus() {
        if (preferencesManager.isServiceRunning()) {
            tvAlarmServiceStatus.setText("✓ Service is ACTIVE - Monitoring battery levels");
            tvAlarmServiceStatus.setTextColor(getColor(R.color.full_battery));
            tvAlarmServiceStatus.setBackgroundResource(R.drawable.status_background_active);
        } else {
            tvAlarmServiceStatus.setText("○ Service is OFF - No battery monitoring");
            tvAlarmServiceStatus.setTextColor(getColor(R.color.text_hint));
            tvAlarmServiceStatus.setBackgroundResource(R.drawable.status_background);
        }
    }

    private void setupListeners() {
        switchAlarmService.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferencesManager.setServiceRunning(isChecked);
            animateSwitchToggle(switchAlarmService);
            if (isChecked) {
                Intent serviceIntent = new Intent(this, BatteryAlarmService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent);
                } else {
                    startService(serviceIntent);
                }
                showSuccessDialog("Alarm Service Started", "🔔 Battery monitoring is now active");
            } else {
                Intent serviceIntent = new Intent(this, BatteryAlarmService.class);
                stopService(serviceIntent);
                showInfoDialog("Alarm Service Stopped", "🔕 Battery monitoring is now off");
            }
            updateAlarmServiceStatus();
        });

        switchSilentMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferencesManager.setSilentModeEnabled(isChecked);
            animateSwitchToggle(switchSilentMode);
            String message = isChecked ?
                    "Silent mode enabled. Alarm will not ring between 10 PM and 6 AM" :
                    "Silent mode disabled. Alarm will ring anytime";
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });

        switchVoiceAnnouncements.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferencesManager.setVoiceAnnouncementsEnabled(isChecked);
            animateSwitchToggle(switchVoiceAnnouncements);
            Toast.makeText(this, isChecked ? "Voice announcements enabled" : "Voice announcements disabled", Toast.LENGTH_SHORT).show();
        });

        switchSms.setOnCheckedChangeListener((buttonView, isChecked) -> {
            String phoneNumber = preferencesManager.getSmsPhoneNumber();

            if (isChecked && TextUtils.isEmpty(phoneNumber)) {
                showWarningDialog("Phone Number Required", "Please enter and save a phone number first");
                switchSms.setChecked(false);
                preferencesManager.setSmsEnabled(false);
            } else if (isChecked && ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                showWarningDialog("Permission Required", "SMS permission is required for SMS alerts");
                switchSms.setChecked(false);
                preferencesManager.setSmsEnabled(false);
                requestSmsPermission();
            } else {
                preferencesManager.setSmsEnabled(isChecked);
                animateSwitchToggle(switchSms);
                updateSmsUiState();
                Toast.makeText(this, isChecked ? "SMS alerts enabled" : "SMS alerts disabled", Toast.LENGTH_SHORT).show();
            }
        });

        sliderVolume.addOnChangeListener((slider, value, fromUser) -> {
            float volume = value / 100f;
            preferencesManager.setAlarmVolume(volume);
            tvVolumeValue.setText(String.format("Volume: %.0f%%", value));
            if (fromUser) {
                animateVolumeChange();
            }
        });

        // TEST VOICE BUTTON
        btnTestVoice.setOnClickListener(v -> {
            animateButtonPress(btnTestVoice);
            if (preferencesManager.isVoiceAnnouncementsEnabled()) {
                if (voiceAnnouncer != null && voiceAnnouncer.isAvailable()) {
                    voiceAnnouncer.announce("This is a test voice announcement. Your voice settings are working correctly.");
                    showSuccessToast("🔊 Testing voice announcement...");
                    btnTestVoice.setText("✅ Voice Tested!");
                    btnTestVoice.postDelayed(() -> btnTestVoice.setText("🎤 Test Voice Announcement"), 2000);
                } else {
                    showWarningDialog("Voice Engine Not Ready", "Voice engine is initializing. Please wait a moment and try again.");
                    voiceAnnouncer = VoiceAnnouncer.getInstance(this);
                }
            } else {
                showWarningDialog("Voice Announcements Disabled", "Please enable Voice Announcements first");
            }
        });

        // TEST SOUND BUTTON
        btnTestSound.setOnClickListener(v -> {
            animateButtonPress(btnTestSound);
            testSoundAlarm();
        });

        // TEST VIBRATION BUTTON
        btnTestVibration.setOnClickListener(v -> {
            animateButtonPress(btnTestVibration);
            testVibration();
        });

        btnSaveNumber.setOnClickListener(v -> {
            animateButtonPress(btnSaveNumber);
            if (preferencesManager.isSmsEnabled()) {
                showWarningDialog("SMS Alerts Active", "Please disable SMS alerts first to change the phone number");
                return;
            }

            String number = etPhoneNumber.getText().toString().trim();
            if (!TextUtils.isEmpty(number)) {
                if (number.length() >= 10 && number.matches("[0-9+]+")) {
                    preferencesManager.setSmsPhoneNumber(number);
                    showSuccessToast("Phone number saved: " + number);
                    updateSmsUiState();
                } else {
                    showWarningDialog("Invalid Number", "Please enter a valid phone number (minimum 10 digits)");
                }
            } else {
                showWarningDialog("Empty Field", "Please enter a valid phone number");
            }
        });

        btnTestSms.setOnClickListener(v -> {
            animateButtonPress(btnTestSms);
            String phoneNumber = preferencesManager.getSmsPhoneNumber();
            if (TextUtils.isEmpty(phoneNumber)) {
                showWarningDialog("No Phone Number", "Please save a phone number first");
                return;
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                showWarningDialog("Permission Required", "SMS permission is required to send test messages");
                requestSmsPermission();
                return;
            }
            sendTestSms(phoneNumber);
        });

        // ABOUT BUTTON - Only View button opens About screen
        btnAboutView.setOnClickListener(v -> {
            animateButtonPress(btnAboutView);
            Intent intent = new Intent(this, AboutActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.zoom_in, R.anim.fade_out);
        });
    }

    private void testSoundAlarm() {
        try {
            if (testMediaPlayer != null) {
                testMediaPlayer.release();
                testMediaPlayer = null;
            }

            AudioManager audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
            float volume = preferencesManager.getAlarmVolume();
            int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int targetVolume = (int) (maxVolume * volume);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0);

            Uri alarmUri = Uri.parse("android.resource://" + getPackageName() + "/raw/alarmtone");
            testMediaPlayer = new MediaPlayer();
            testMediaPlayer.setDataSource(this, alarmUri);
            testMediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            testMediaPlayer.prepare();
            testMediaPlayer.setVolume(volume, volume);
            testMediaPlayer.start();

            showSuccessToast("🔔 Testing alarm sound at " + (int)(volume * 100) + "% volume");

            btnTestSound.setText("🔊 Playing...");
            btnTestSound.postDelayed(() -> btnTestSound.setText("🔊 Test Sound"), 5000);

            new android.os.Handler().postDelayed(() -> {
                if (testMediaPlayer != null && testMediaPlayer.isPlaying()) {
                    testMediaPlayer.stop();
                    testMediaPlayer.release();
                    testMediaPlayer = null;
                }
            }, 5000);

        } catch (Exception e) {
            e.printStackTrace();
            showErrorDialog("Test Failed", "Failed to play test sound: " + e.getMessage());
        }
    }

    private void testVibration() {
        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 500, 300, 500, 300, 500};
            vibrator.vibrate(pattern, -1);
            showSuccessToast("📳 Testing vibration pattern");

            btnTestVibration.setText("📳 Vibrating...");
            btnTestVibration.postDelayed(() -> btnTestVibration.setText("📳 Test Vibration"), 2000);
        } else {
            showWarningDialog("Vibration Not Supported", "Your device doesn't support vibration");
        }
    }

    private void sendTestSms(String phoneNumber) {
        try {
            String message = "Test SMS from Battery Alarm App. Your low battery alerts are working!";
            SmsManager smsManager = SmsManager.getDefault();
            ArrayList<String> parts = smsManager.divideMessage(message);
            smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null);
            showSuccessToast("📤 Test SMS sent to " + phoneNumber);

            btnTestSms.setText("✓ Sent!");
            btnTestSms.postDelayed(() -> btnTestSms.setText("📤 Send Test SMS"), 3000);
        } catch (Exception e) {
            e.printStackTrace();
            showErrorDialog("SMS Failed", "Failed to send SMS: " + e.getMessage());
        }
    }

    private void animateSwitchToggle(SwitchMaterial switchView) {
        switchView.animate()
                .scaleX(1.1f)
                .scaleY(1.1f)
                .setDuration(150)
                .withEndAction(() -> {
                    switchView.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(150)
                            .start();
                })
                .start();
    }

    private void animateVolumeChange() {
        sliderVolume.animate()
                .scaleX(1.02f)
                .scaleY(1.02f)
                .setDuration(100)
                .withEndAction(() -> {
                    sliderVolume.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(100)
                            .start();
                })
                .start();
    }

    private void animateButtonPress(android.view.View button) {
        button.animate()
                .scaleX(0.95f)
                .scaleY(0.95f)
                .setDuration(100)
                .withEndAction(() -> {
                    button.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(100)
                            .start();
                })
                .start();
    }

    private void updateSmsUiState() {
        boolean smsEnabled = preferencesManager.isSmsEnabled();
        String phoneNumber = preferencesManager.getSmsPhoneNumber();

        etPhoneNumber.setEnabled(!smsEnabled);
        btnSaveNumber.setEnabled(!smsEnabled);

        if (smsEnabled) {
            etPhoneNumber.setAlpha(0.5f);
            btnSaveNumber.setAlpha(0.5f);
            tvSmsStatus.setText("✓ SMS alerts active - Phone number locked");
            tvSmsStatus.setTextColor(getColor(R.color.full_battery));
            tvSmsStatus.setBackgroundResource(R.drawable.status_background_active);
        } else {
            etPhoneNumber.setAlpha(1.0f);
            btnSaveNumber.setAlpha(1.0f);
            if (TextUtils.isEmpty(phoneNumber)) {
                tvSmsStatus.setText("⚠️ No phone number configured");
                tvSmsStatus.setTextColor(getColor(R.color.low_battery));
                tvSmsStatus.setBackgroundResource(R.drawable.status_background);
            } else {
                tvSmsStatus.setText("📱 SMS alerts disabled - Number: " + phoneNumber);
                tvSmsStatus.setTextColor(getColor(R.color.text_secondary));
                tvSmsStatus.setBackgroundResource(R.drawable.status_background);
            }
        }
    }

    private void showSuccessToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void showSuccessDialog(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setIcon(android.R.drawable.ic_dialog_info)
                .show();
    }

    private void showInfoDialog(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setIcon(android.R.drawable.ic_dialog_info)
                .show();
    }

    private void showWarningDialog(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void showErrorDialog(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void checkSmsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            requestSmsPermission();
        }
    }

    private void requestSmsPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.SEND_SMS},
                SMS_PERMISSION_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == SMS_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showSuccessToast("✅ SMS permission granted");
                if (preferencesManager.isSmsEnabled() && !TextUtils.isEmpty(preferencesManager.getSmsPhoneNumber())) {
                    switchSms.setChecked(true);
                }
            } else {
                showWarningDialog("Permission Denied", "SMS permission denied. SMS alerts won't work.");
                switchSms.setChecked(false);
                preferencesManager.setSmsEnabled(false);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (testMediaPlayer != null) {
            testMediaPlayer.release();
            testMediaPlayer = null;
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }
}