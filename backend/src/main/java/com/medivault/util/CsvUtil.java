package com.medivault.util;

import java.util.ArrayList;
import java.util.List;

/**
 * RFC-4180 CSV parsing, formatting, and spreadsheet formula-injection protection.
 */
public final class CsvUtil {
    private CsvUtil() {}

    public static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        if (line == null) {
            return fields;
        }
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }
        fields.add(current.toString());
        return fields;
    }

    public static String formatRow(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeField(fields.get(i)));
        }
        return sb.toString();
    }

    public static String escapeField(String value) {
        if (value == null) {
            return "\"\"";
        }
        String cleaned = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ');
        boolean needsQuotes = cleaned.contains(",") || cleaned.contains("\"") || cleaned.contains(" ");
        if (!needsQuotes && !cleaned.isEmpty()) {
            return cleaned;
        }
        return "\"" + cleaned.replace("\"", "\"\"") + "\"";
    }

    /**
     * Protects exported CSV cells against spreadsheet formula injection (=, +, -, @, tab, CR).
     */
    public static String sanitizeForExport(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String trimmed = value.stripLeading();
        char first = value.charAt(0);
        char firstNonSpace = trimmed.isEmpty() ? first : trimmed.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r'
                || firstNonSpace == '=' || firstNonSpace == '+' || firstNonSpace == '-' || firstNonSpace == '@') {
            return "'" + value;
        }
        return value;
    }
}
