package com.example.batteryalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.card.MaterialCardView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BatteryHealthActivity extends AppCompatActivity {

    private TextView tvWearLevel, tvTemperature, tvVoltage, tvHealthStatus;
    private TextView tvChargingSpeed, tvChargingType, tvEstFullCharge;
    private TextView tvRemainingTime, tvBatteryCapacity, tvCalibrationHint;
    private TextView tvHistorySummary;
    private Spinner spinnerHistoryRange;
    private Button btnCalibrate;
    private MaterialCardView cardHealth, cardCharging, cardBatteryLife, cardHistory;

    private PreferencesManager preferencesManager;
    private List<BatteryDataPoint> batteryHistory;
    private SimpleDateFormat timeFormat;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateBatteryStats(intent);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_battery_health);

        initViews();
        setupToolbar();
        initData();
        setupListeners();
        registerBatteryReceiver();
        loadHistory();
        checkCalibrationReminder();

        // Force light background for better visibility
        getWindow().getDecorView().setBackgroundColor(getColor(R.color.background));
    }

    private void initViews() {
        tvWearLevel = findViewById(R.id.tvWearLevel);
        tvTemperature = findViewById(R.id.tvTemperature);
        tvVoltage = findViewById(R.id.tvVoltage);
        tvHealthStatus = findViewById(R.id.tvHealthStatus);
        tvChargingSpeed = findViewById(R.id.tvChargingSpeed);
        tvChargingType = findViewById(R.id.tvChargingType);
        tvEstFullCharge = findViewById(R.id.tvEstFullCharge);
        tvRemainingTime = findViewById(R.id.tvRemainingTime);
        tvBatteryCapacity = findViewById(R.id.tvBatteryCapacity);
        tvCalibrationHint = findViewById(R.id.tvCalibrationHint);
        tvHistorySummary = findViewById(R.id.tvHistorySummary);
        spinnerHistoryRange = findViewById(R.id.spinnerHistoryRange);
        btnCalibrate = findViewById(R.id.btnCalibrate);

        // Initialize cards
        cardHealth = findViewById(R.id.cardHealth);
        cardCharging = findViewById(R.id.cardCharging);
        cardBatteryLife = findViewById(R.id.cardBatteryLife);
        cardHistory = findViewById(R.id.cardHistory);

        timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Battery Health");
            getSupportActionBar().setHomeAsUpIndicator(android.R.drawable.ic_menu_close_clear_cancel);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setBackgroundColor(getColor(R.color.primary));
    }

    private void initData() {
        preferencesManager = new PreferencesManager(this);
        batteryHistory = preferencesManager.getBatteryHistory();
    }

    private void setupListeners() {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.history_ranges, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerHistoryRange.setAdapter(adapter);

        spinnerHistoryRange.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateGraph(position);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        btnCalibrate.setOnClickListener(v -> showCalibrationDialog());
    }

    private void registerBatteryReceiver() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, filter);
    }

    private void updateBatteryStats(Intent intent) {
        if (intent == null) return;

        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int batteryPct = (int) ((level / (float) scale) * 100);

        float temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0f;
        int voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);

        boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL;

        updateHealthMetrics(batteryPct, temperature, voltage, health);
        updateChargingInfo(isCharging, plugged, batteryPct);
        updateBatteryLife(batteryPct, isCharging);

        saveBatteryDataPoint(batteryPct, temperature, voltage, isCharging, health);
    }

    private void updateHealthMetrics(int level, float temp, int voltage, int health) {
        int currentCapacity = preferencesManager.getBatteryCapacity();
        int wearLevel = 100 - currentCapacity;

        tvWearLevel.setText(String.format(Locale.getDefault(), "%d%%", wearLevel));
        tvTemperature.setText(String.format(Locale.getDefault(), "%.1f°C", temp));
        tvVoltage.setText(String.format(Locale.getDefault(), "%d mV", voltage));

        String healthStatus;
        int healthColor;
        if (wearLevel <= 10) {
            healthStatus = "Excellent";
            healthColor = getColor(R.color.full_battery);
        } else if (wearLevel <= 20) {
            healthStatus = "Good";
            healthColor = getColor(R.color.full_battery);
        } else if (wearLevel <= 30) {
            healthStatus = "Fair";
            healthColor = getColor(R.color.charging);
        } else if (wearLevel <= 40) {
            healthStatus = "Poor";
            healthColor = getColor(R.color.low_battery);
        } else {
            healthStatus = "Critical - Consider Replacement";
            healthColor = getColor(R.color.low_battery);
        }

        tvHealthStatus.setText(healthStatus);
        tvHealthStatus.setTextColor(healthColor);

        if (temp > 45) {
            tvTemperature.setTextColor(getColor(R.color.low_battery));
        } else if (temp > 35) {
            tvTemperature.setTextColor(getColor(R.color.charging));
        } else {
            tvTemperature.setTextColor(getColor(R.color.full_battery));
        }
    }

    private void updateChargingInfo(boolean isCharging, int plugged, int currentLevel) {
        if (isCharging) {
            String chargingType;
            String chargingSpeed;
            int speedColor;

            if (plugged == BatteryManager.BATTERY_PLUGGED_USB) {
                chargingType = "USB (Slow)";
                chargingSpeed = "Slow Charging";
                speedColor = getColor(R.color.charging);
            } else if (plugged == BatteryManager.BATTERY_PLUGGED_AC) {
                chargingType = "AC (Fast)";
                chargingSpeed = "Fast Charging";
                speedColor = getColor(R.color.full_battery);
            } else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) {
                chargingType = "Wireless";
                chargingSpeed = "Wireless Charging";
                speedColor = getColor(R.color.primary);
            } else {
                chargingType = "Unknown";
                chargingSpeed = "Charging";
                speedColor = getColor(R.color.charging);
            }

            tvChargingType.setText(chargingType);
            tvChargingSpeed.setText(chargingSpeed);
            tvChargingSpeed.setTextColor(speedColor);

            int remainingPercent = 100 - currentLevel;
            int estimatedMinutes = remainingPercent * 2;
            String estTime = formatTime(estimatedMinutes);
            tvEstFullCharge.setText(estTime);
        } else {
            tvChargingSpeed.setText("Not Charging");
            tvChargingType.setText("N/A");
            tvEstFullCharge.setText("N/A");
            tvChargingSpeed.setTextColor(getColor(R.color.text_secondary));
        }
    }

    private void updateBatteryLife(int currentLevel, boolean isCharging) {
        if (!isCharging && currentLevel > 0) {
            int drainRate = calculateDrainRate();
            if (drainRate > 0) {
                int estimatedMinutes = (currentLevel * 60) / drainRate;
                String remainingTime = formatTime(estimatedMinutes);
                tvRemainingTime.setText(remainingTime);
            } else {
                tvRemainingTime.setText("Calculating...");
            }
        } else if (isCharging) {
            tvRemainingTime.setText("Charging...");
        } else {
            tvRemainingTime.setText("N/A");
        }

        int capacity = preferencesManager.getBatteryCapacity();
        tvBatteryCapacity.setText(capacity + "%");

        if (capacity < 80) {
            tvBatteryCapacity.setTextColor(getColor(R.color.low_battery));
        } else if (capacity < 90) {
            tvBatteryCapacity.setTextColor(getColor(R.color.charging));
        } else {
            tvBatteryCapacity.setTextColor(getColor(R.color.full_battery));
        }
    }

    private int calculateDrainRate() {
        List<BatteryDataPoint> history = preferencesManager.getBatteryHistory();
        if (history.size() < 2) return 0;

        int totalDrain = 0;
        int samples = 0;

        for (int i = history.size() - 1; i > 0 && i > history.size() - 10; i--) {
            BatteryDataPoint current = history.get(i);
            BatteryDataPoint previous = history.get(i - 1);

            if (!current.isCharging() && !previous.isCharging()) {
                long timeDiff = current.getTimestamp() - previous.getTimestamp();
                int levelDiff = previous.getLevel() - current.getLevel();

                if (timeDiff > 0 && levelDiff > 0) {
                    int drainPerHour = (int) ((levelDiff * 60 * 60 * 1000) / timeDiff);
                    totalDrain += drainPerHour;
                    samples++;
                }
            }
        }

        return samples > 0 ? totalDrain / samples : 0;
    }

    private String formatTime(int minutes) {
        if (minutes < 60) {
            return minutes + " min";
        } else {
            int hours = minutes / 60;
            int mins = minutes % 60;
            return String.format(Locale.getDefault(), "%d hr %d min", hours, mins);
        }
    }

    private void saveBatteryDataPoint(int level, float temp, int voltage, boolean isCharging, int health) {
        BatteryDataPoint point = new BatteryDataPoint(
                System.currentTimeMillis(), level, temp, voltage, isCharging, health
        );

        batteryHistory.add(point);

        if (batteryHistory.size() > 1000) {
            batteryHistory = batteryHistory.subList(batteryHistory.size() - 1000, batteryHistory.size());
        }

        preferencesManager.saveBatteryHistory(batteryHistory);
    }

    private void loadHistory() {
        batteryHistory = preferencesManager.getBatteryHistory();
        updateGraph(0);
    }

    private void updateGraph(int rangePosition) {
        if (batteryHistory.isEmpty()) {
            tvHistorySummary.setText("No history data yet. Check back later.");
            return;
        }

        long cutoffTime = getCutoffTime(rangePosition);
        List<BatteryDataPoint> filteredData = new ArrayList<>();

        for (BatteryDataPoint point : batteryHistory) {
            if (point.getTimestamp() >= cutoffTime) {
                filteredData.add(point);
            }
        }

        if (!filteredData.isEmpty()) {
            BatteryDataPoint first = filteredData.get(0);
            BatteryDataPoint last = filteredData.get(filteredData.size() - 1);

            String summary = String.format(Locale.getDefault(),
                    "📈 %s - %s\n\n📊 Average: %.0f%%\n📉 Min: %d%%\n📈 Max: %d%%\n📅 Total records: %d",
                    timeFormat.format(new Date(first.getTimestamp())),
                    timeFormat.format(new Date(last.getTimestamp())),
                    calculateAverageLevel(filteredData),
                    getMinLevel(filteredData),
                    getMaxLevel(filteredData),
                    filteredData.size()
            );

            tvHistorySummary.setText(summary);
        } else {
            tvHistorySummary.setText("No data for selected range.");
        }
    }

    private long getCutoffTime(int rangePosition) {
        Calendar cal = Calendar.getInstance();
        switch (rangePosition) {
            case 0:
                cal.add(Calendar.DAY_OF_YEAR, -7);
                break;
            case 1:
                cal.add(Calendar.DAY_OF_YEAR, -30);
                break;
            case 2:
                cal.add(Calendar.DAY_OF_YEAR, -90);
                break;
            case 3:
                return 0;
            default:
                cal.add(Calendar.DAY_OF_YEAR, -7);
        }
        return cal.getTimeInMillis();
    }

    private float calculateAverageLevel(List<BatteryDataPoint> data) {
        if (data.isEmpty()) return 0;
        int sum = 0;
        for (BatteryDataPoint point : data) {
            sum += point.getLevel();
        }
        return sum / (float) data.size();
    }

    private int getMinLevel(List<BatteryDataPoint> data) {
        if (data.isEmpty()) return 0;
        int min = 100;
        for (BatteryDataPoint point : data) {
            if (point.getLevel() < min) min = point.getLevel();
        }
        return min;
    }

    private int getMaxLevel(List<BatteryDataPoint> data) {
        if (data.isEmpty()) return 0;
        int max = 0;
        for (BatteryDataPoint point : data) {
            if (point.getLevel() > max) max = point.getLevel();
        }
        return max;
    }

    private void checkCalibrationReminder() {
        long lastCalibration = preferencesManager.getLastCalibration();
        long now = System.currentTimeMillis();
        long threeMonths = 90L * 24 * 60 * 60 * 1000;

        if (lastCalibration == 0) {
            tvCalibrationHint.setText("💡 Tip: Calibrate your battery monthly for accurate readings");
            tvCalibrationHint.setTextColor(getColor(R.color.text_hint));
        } else if (now - lastCalibration > threeMonths) {
            tvCalibrationHint.setText("⚠️ Battery calibration recommended (3+ months since last calibration)");
            tvCalibrationHint.setTextColor(getColor(R.color.charging));
        } else {
            long daysLeft = (threeMonths - (now - lastCalibration)) / (24 * 60 * 60 * 1000);
            tvCalibrationHint.setText(String.format("✓ Last calibration: %s ago. Next reminder in %d days",
                    formatTimeAgo(lastCalibration), daysLeft));
            tvCalibrationHint.setTextColor(getColor(R.color.full_battery));
        }
    }

    private void showCalibrationDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Battery Calibration")
                .setMessage("To calibrate your battery:\n\n" +
                        "1. Use your device until it shuts down (0%)\n" +
                        "2. Charge to 100% without interruption\n" +
                        "3. Keep charging for 2 more hours\n" +
                        "4. Restart your device\n\n" +
                        "This will reset battery stats for accurate readings.")
                .setPositiveButton("I've Completed", (dialog, which) -> {
                    preferencesManager.setLastCalibration(System.currentTimeMillis());
                    preferencesManager.setBatteryCapacity(100);
                    Toast.makeText(this, "Calibration recorded! Battery health reset.", Toast.LENGTH_LONG).show();
                    checkCalibrationReminder();
                })
                .setNegativeButton("Remind Later", null)
                .setNeutralButton("Learn More", (dialog, which) -> {
                    Toast.makeText(this, "Calibration helps maintain battery accuracy", Toast.LENGTH_LONG).show();
                })
                .show();
    }

    private String formatTimeAgo(long timestamp) {
        long diff = System.currentTimeMillis() - timestamp;
        long days = diff / (24 * 60 * 60 * 1000);
        if (days < 30) return days + " days";
        long months = days / 30;
        return months + " months";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(batteryReceiver);
    }
}