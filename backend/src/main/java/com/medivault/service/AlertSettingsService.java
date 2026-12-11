package com.medivault.service;

import com.medivault.model.AlertSettings;
import com.medivault.repository.AlertSettingsRepository;

import java.util.Map;

/**
 * Manages per-user expiry and low-stock alert preferences.
 */
public class AlertSettingsService {
    private final AlertSettingsRepository repository;

    public AlertSettingsService(AlertSettingsRepository repository) {
        this.repository = repository;
    }

    public AlertSettings getSettings(String userId) {
        return repository.findOrDefault(userId);
    }

    public Map<String, Object> updateSettings(
            String userId,
            boolean enable7Days,
            boolean enable15Days,
            boolean enable30Days,
            Integer customWarningDays,
            Integer defaultLowStockThreshold,
            boolean lowStockAlertsEnabled) {
        if (customWarningDays == null || customWarningDays < 1 || customWarningDays > 365) {
            throw new IllegalArgumentException("Custom warning days must be between 1 and 365.");
        }
        if (defaultLowStockThreshold == null || defaultLowStockThreshold < 0) {
            throw new IllegalArgumentException("Default low-stock threshold must be 0 or greater.");
        }

        AlertSettings settings = new AlertSettings(
                userId,
                enable7Days,
                enable15Days,
                enable30Days,
                customWarningDays,
                defaultLowStockThreshold,
                lowStockAlertsEnabled
        );
        repository.save(settings);
        return settings.toMap();
    }
}
