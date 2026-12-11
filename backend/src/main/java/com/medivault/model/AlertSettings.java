package com.medivault.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-user custom expiry alert and low-stock threshold preferences.
 */
public class AlertSettings {
    private final String userId;
    private boolean enable7Days;
    private boolean enable15Days;
    private boolean enable30Days;
    private int customWarningDays;
    private int defaultLowStockThreshold;
    private boolean lowStockAlertsEnabled;

    public AlertSettings(
            String userId,
            boolean enable7Days,
            boolean enable15Days,
            boolean enable30Days,
            int customWarningDays,
            int defaultLowStockThreshold,
            boolean lowStockAlertsEnabled) {
        this.userId = userId;
        this.enable7Days = enable7Days;
        this.enable15Days = enable15Days;
        this.enable30Days = enable30Days;
        this.customWarningDays = customWarningDays;
        this.defaultLowStockThreshold = defaultLowStockThreshold;
        this.lowStockAlertsEnabled = lowStockAlertsEnabled;
    }

    public static AlertSettings defaultsFor(String userId) {
        return new AlertSettings(userId, true, true, true, 30, 5, true);
    }

    public String getUserId() { return userId; }
    public boolean isEnable7Days() { return enable7Days; }
    public void setEnable7Days(boolean enable7Days) { this.enable7Days = enable7Days; }
    public boolean isEnable15Days() { return enable15Days; }
    public void setEnable15Days(boolean enable15Days) { this.enable15Days = enable15Days; }
    public boolean isEnable30Days() { return enable30Days; }
    public void setEnable30Days(boolean enable30Days) { this.enable30Days = enable30Days; }
    public int getCustomWarningDays() { return customWarningDays; }
    public void setCustomWarningDays(int customWarningDays) { this.customWarningDays = customWarningDays; }
    public int getDefaultLowStockThreshold() { return defaultLowStockThreshold; }
    public void setDefaultLowStockThreshold(int defaultLowStockThreshold) { this.defaultLowStockThreshold = defaultLowStockThreshold; }
    public boolean isLowStockAlertsEnabled() { return lowStockAlertsEnabled; }
    public void setLowStockAlertsEnabled(boolean lowStockAlertsEnabled) { this.lowStockAlertsEnabled = lowStockAlertsEnabled; }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("enable7Days", enable7Days);
        map.put("enable15Days", enable15Days);
        map.put("enable30Days", enable30Days);
        map.put("customWarningDays", customWarningDays);
        map.put("defaultLowStockThreshold", defaultLowStockThreshold);
        map.put("lowStockAlertsEnabled", lowStockAlertsEnabled);
        return map;
    }
}
