package com.medivault.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Date and expiry calculation helpers using java.time.LocalDate.
 */
public final class DateUtil {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    private DateUtil() {}

    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), ISO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "" : date.format(ISO);
    }

    public static long daysUntilExpiry(LocalDate expiryDate) {
        if (expiryDate == null) {
            return Long.MAX_VALUE;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
    }

    /**
     * Classifies expiry status dynamically relative to today's LocalDate:
     * - EXPIRED: days < 0
     * - EXPIRING_7: 0 <= days <= 7
     * - EXPIRING_30: 8 <= days <= 30
     * - SAFE: days > 30
     */
    public static String classifyExpiryStatus(LocalDate expiryDate) {
        long days = daysUntilExpiry(expiryDate);
        if (days < 0) {
            return "EXPIRED";
        } else if (days <= 7) {
            return "EXPIRING_7";
        } else if (days <= 30) {
            return "EXPIRING_30";
        } else {
            return "SAFE";
        }
    }
}
