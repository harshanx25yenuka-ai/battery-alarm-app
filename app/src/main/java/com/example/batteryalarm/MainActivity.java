package com.example.batteryalarm;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.CircularProgressIndicator;

public class MainActivity extends AppCompatActivity {

    private TextView tvBatteryLevel, tvBatteryStatus;
    private TextView tvLowBatteryValue, tvFullBatteryValue;
    private SeekBar sbLowBattery, sbFullBattery;
    private Button btnBatteryHealth, btnSettings;
    private MaterialCardView cardBatteryLevel, cardThresholds;

    private PreferencesManager preferencesManager;
    private CircularProgressIndicator circularProgress;
    private Animation pulseAnimation;

    private static final int NOTIFICATION_PERMISSION_CODE = 1001;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int batteryPct = (int) ((level / (float) scale) * 100);

            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int plugType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);

            String statusText = "";

            switch (status) {
                case BatteryManager.BATTERY_STATUS_CHARGING:
                    if (plugType == BatteryManager.BATTERY_PLUGGED_USB) {
                        statusText = "USB Charging ⚡";
                    } else if (plugType == BatteryManager.BATTERY_PLUGGED_AC) {
                        statusText = "AC Charging ⚡🔌";
                    } else {
                        statusText = "Charging ⚡";
                    }
                    break;
                case BatteryManager.BATTERY_STATUS_DISCHARGING:
                    statusText = "Discharging 🔋";
                    break;
                case BatteryManager.BATTERY_STATUS_FULL:
                    statusText = "Full Charge ✅";
                    break;
                default:
                    statusText = "Unknown";
            }

            // Animate battery level change
            animateBatteryLevelChange(batteryPct);
            tvBatteryStatus.setText(statusText);
            circularProgress.setProgress(batteryPct);

            if (batteryPct <= 20) {
                tvBatteryLevel.setTextColor(getColor(R.color.low_battery));
                circularProgress.setIndicatorColor(getColor(R.color.low_battery));
                tvBatteryStatus.setTextColor(getColor(R.color.low_battery));
                startBatteryWarningAnimation();
            } else if (batteryPct >= 90) {
                tvBatteryLevel.setTextColor(getColor(R.color.full_battery));
                circularProgress.setIndicatorColor(getColor(R.color.full_battery));
                tvBatteryStatus.setTextColor(getColor(R.color.full_battery));
                stopBatteryWarningAnimation();
            } else {
                tvBatteryLevel.setTextColor(getColor(R.color.text_primary));
                circularProgress.setIndicatorColor(getColor(R.color.primary));
                tvBatteryStatus.setTextColor(getColor(R.color.text_secondary));
                stopBatteryWarningAnimation();
            }
        }
    };

    private void animateBatteryLevelChange(int newLevel) {
        tvBatteryLevel.animate()
                .scaleX(1.1f)
                .scaleY(1.1f)
                .setDuration(200)
                .withEndAction(() -> {
                    tvBatteryLevel.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(200)
                            .start();
                })
                .start();

        tvBatteryLevel.setText(String.format("%d%%", newLevel));
    }

    private void startBatteryWarningAnimation() {
        if (pulseAnimation != null && cardBatteryLevel != null) {
            cardBatteryLevel.startAnimation(pulseAnimation);
        }
    }

    private void stopBatteryWarningAnimation() {
        if (cardBatteryLevel != null) {
            cardBatteryLevel.clearAnimation();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        preferencesManager = new PreferencesManager(this);

        initViews();
        loadAnimations();
        setupListeners();
        checkPermissions();
        registerBatteryReceiver();
        loadSavedSettings();
        startAlarmServiceIfNeeded();
        animateCardsIn();
    }

    private void initViews() {
        tvBatteryLevel = findViewById(R.id.tvBatteryLevel);
        tvBatteryStatus = findViewById(R.id.tvBatteryStatus);
        tvLowBatteryValue = findViewById(R.id.tvLowBatteryValue);
        tvFullBatteryValue = findViewById(R.id.tvFullBatteryValue);
        sbLowBattery = findViewById(R.id.sbLowBattery);
        sbFullBattery = findViewById(R.id.sbFullBattery);
        circularProgress = findViewById(R.id.circularProgress);
        btnBatteryHealth = findViewById(R.id.btnBatteryHealth);
        btnSettings = findViewById(R.id.btnSettings);
        cardBatteryLevel = findViewById(R.id.cardBatteryLevel);
        cardThresholds = findViewById(R.id.cardThresholds);

        circularProgress.setMax(100);
    }

    private void loadAnimations() {
        pulseAnimation = AnimationUtils.loadAnimation(this, R.anim.pulse_animation);
    }

    private void animateCardsIn() {
        if (cardBatteryLevel != null) {
            cardBatteryLevel.setAlpha(0f);
            cardBatteryLevel.setTranslationY(50f);
            cardBatteryLevel.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(500)
                    .setStartDelay(100)
                    .start();
        }

        if (cardThresholds != null) {
            cardThresholds.setAlpha(0f);
            cardThresholds.setTranslationY(50f);
            cardThresholds.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(500)
                    .setStartDelay(300)
                    .start();
        }
    }

    private void setupListeners() {
        sbLowBattery.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int actualValue = progress + 10;
                tvLowBatteryValue.setText(String.format("%d%%", actualValue));
                if (fromUser) {
                    preferencesManager.setLowBatteryThreshold(actualValue);
                    animateThresholdChange(tvLowBatteryValue);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbFullBattery.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int actualValue = progress + 70;
                tvFullBatteryValue.setText(String.format("%d%%", actualValue));
                if (fromUser) {
                    preferencesManager.setFullBatteryThreshold(actualValue);
                    animateThresholdChange(tvFullBatteryValue);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnBatteryHealth.setOnClickListener(v -> {
            animateButtonPress(btnBatteryHealth);
            Intent intent = new Intent(this, BatteryHealthActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        btnSettings.setOnClickListener(v -> {
            animateButtonPress(btnSettings);
            Intent intent = new Intent(this, SettingsActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
    }

    private void animateThresholdChange(TextView textView) {
        textView.animate()
                .scaleX(1.2f)
                .scaleY(1.2f)
                .setDuration(150)
                .withEndAction(() -> {
                    textView.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(150)
                            .start();
                })
                .start();
    }

    private void animateButtonPress(Button button) {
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

    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        NOTIFICATION_PERMISSION_CODE);
            }
        }
    }

    private void startAlarmServiceIfNeeded() {
        // Only start service if toggle is enabled
        if (preferencesManager.isServiceRunning()) {
            Intent serviceIntent = new Intent(this, BatteryAlarmService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
        }
    }

    private void loadSavedSettings() {
        int lowThreshold = preferencesManager.getLowBatteryThreshold();
        int fullThreshold = preferencesManager.getFullBatteryThreshold();

        int lowProgress = lowThreshold - 10;
        int fullProgress = fullThreshold - 70;

        sbLowBattery.setProgress(lowProgress);
        sbFullBattery.setProgress(fullProgress);
        tvLowBatteryValue.setText(String.format("%d%%", lowThreshold));
        tvFullBatteryValue.setText(String.format("%d%%", fullThreshold));
    }

    private void registerBatteryReceiver() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, filter);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "✅ Notification permission granted", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(batteryReceiver);
    }
}