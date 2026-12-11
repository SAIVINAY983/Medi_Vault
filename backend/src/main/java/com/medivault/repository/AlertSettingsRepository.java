package com.medivault.repository;

import com.medivault.model.AlertSettings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CSV persistence for per-user AlertSettings.
 */
public class AlertSettingsRepository {
    private static final String FILE_NAME = "alert_settings.csv";
    private static final List<String> HEADERS = List.of(
            "userId", "enable7Days", "enable15Days", "enable30Days",
            "customWarningDays", "defaultLowStockThreshold", "lowStockAlertsEnabled"
    );

    private final CsvStore store;
    private final Map<String, AlertSettings> byUserId = new HashMap<>();

    public AlertSettingsRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        byUserId.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 7) continue;
            AlertSettings s = new AlertSettings(
                    row.get(0),
                    Boolean.parseBoolean(row.get(1).trim()),
                    Boolean.parseBoolean(row.get(2).trim()),
                    Boolean.parseBoolean(row.get(3).trim()),
                    parseInt(row.get(4), 30),
                    parseInt(row.get(5), 5),
                    Boolean.parseBoolean(row.get(6).trim())
            );
            byUserId.put(s.getUserId(), s);
        }
    }

    private int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (AlertSettings s : byUserId.values()) {
            rows.add(List.of(
                    s.getUserId(),
                    String.valueOf(s.isEnable7Days()),
                    String.valueOf(s.isEnable15Days()),
                    String.valueOf(s.isEnable30Days()),
                    String.valueOf(s.getCustomWarningDays()),
                    String.valueOf(s.getDefaultLowStockThreshold()),
                    String.valueOf(s.isLowStockAlertsEnabled())
            ));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized AlertSettings findOrDefault(String userId) {
        return byUserId.getOrDefault(userId, AlertSettings.defaultsFor(userId));
    }

    public synchronized void save(AlertSettings settings) {
        byUserId.put(settings.getUserId(), settings);
        persist();
    }
}
