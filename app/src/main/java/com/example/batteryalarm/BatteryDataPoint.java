package com.example.batteryalarm;

public class BatteryDataPoint {
    private long timestamp;
    private int level;
    private float temperature;
    private int voltage;
    private boolean isCharging;
    private int health;

    public BatteryDataPoint(long timestamp, int level, float temperature, int voltage, boolean isCharging, int health) {
        this.timestamp = timestamp;
        this.level = level;
        this.temperature = temperature;
        this.voltage = voltage;
        this.isCharging = isCharging;
        this.health = health;
    }

    public long getTimestamp() { return timestamp; }
    public int getLevel() { return level; }
    public float getTemperature() { return temperature; }
    public int getVoltage() { return voltage; }
    public boolean isCharging() { return isCharging; }
    public int getHealth() { return health; }
}