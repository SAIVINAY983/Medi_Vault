package com.medivault.service;

import com.medivault.model.FamilyMember;
import com.medivault.model.Medicine;
import com.medivault.repository.FamilyRepository;
import com.medivault.repository.MedicineRepository;
import com.medivault.util.CsvUtil;
import com.medivault.util.DateUtil;
import com.medivault.util.ValidationUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates and imports medicine records in bulk from CSV files.
 */
public class ImportService {
    public static final List<String> REQUIRED_COLUMNS = List.of(
            "medicineName", "category", "familyMember", "batchNumber",
            "quantity", "minimumStock", "expiryDate", "purchaseDate", "notes"
    );

    private final MedicineService medicineService;
    private final MedicineRepository medicineRepository;
    private final FamilyRepository familyRepository;

    public ImportService(
            MedicineService medicineService,
            MedicineRepository medicineRepository,
            FamilyRepository familyRepository) {
        this.medicineService = medicineService;
        this.medicineRepository = medicineRepository;
        this.familyRepository = familyRepository;
    }

    public String getTemplateCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append(CsvUtil.formatRow(REQUIRED_COLUMNS)).append("\r\n");
        sb.append(CsvUtil.formatRow(List.of(
                "Paracetamol 500mg", "Pain Relief", "General Household", "BTH-2026-01",
                "20", "5", LocalDate.now().plusMonths(6).toString(), LocalDate.now().toString(), "First-aid cabinet"
        ))).append("\r\n");
        sb.append(CsvUtil.formatRow(List.of(
                "Vitamin D3", "Vitamins & Supplements", "", "VD3-102",
                "30", "10", LocalDate.now().plusMonths(12).toString(), "", "Daily supplement"
        ))).append("\r\n");
        return sb.toString();
    }

    public Map<String, Object> previewImport(String userId, String csvContent) {
        ValidationResult parsed = parseAndValidate(userId, csvContent);
        return buildPreviewPayload(parsed);
    }

    public Map<String, Object> confirmImport(String userId, String csvContent, boolean allowDuplicates) {
        ValidationResult parsed = parseAndValidate(userId, csvContent);

        int importedCount = 0;
        int skippedDuplicates = 0;

        for (ParsedRow row : parsed.rows) {
            if (!row.valid) continue;
            if (row.duplicate && !allowDuplicates) {
                skippedDuplicates++;
                continue;
            }
            medicineService.createMedicine(
                    userId,
                    row.medicineName,
                    row.category,
                    row.resolvedFamilyId,
                    row.batchNumber,
                    row.quantity,
                    row.minimumStock,
                    row.expiryDate,
                    row.purchaseDate,
                    row.notes,
                    true,
                    true
            );
            importedCount++;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("importedCount", importedCount);
        result.put("skippedDuplicates", skippedDuplicates);
        result.put("invalidCount", parsed.invalidCount);
        result.put("rejectedCsv", parsed.rejectedCsv);
        return result;
    }

    private Map<String, Object> buildPreviewPayload(ValidationResult parsed) {
        List<Map<String, Object>> rowMaps = new ArrayList<>(parsed.rows.size());
        for (ParsedRow r : parsed.rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rowNumber", r.rowNumber);
            m.put("medicineName", r.medicineName);
            m.put("category", r.category);
            m.put("familyMember", r.familyMemberName);
            m.put("batchNumber", r.batchNumber);
            m.put("quantity", r.rawQuantity);
            m.put("minimumStock", r.rawMinimumStock);
            m.put("expiryDate", r.expiryDate);
            m.put("purchaseDate", r.purchaseDate);
            m.put("notes", r.notes);
            m.put("valid", r.valid);
            m.put("duplicate", r.duplicate);
            m.put("errors", r.errors);
            rowMaps.add(m);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("totalRows", parsed.rows.size());
        payload.put("validCount", parsed.validCount);
        payload.put("invalidCount", parsed.invalidCount);
        payload.put("duplicateCount", parsed.duplicateCount);
        payload.put("rows", rowMaps);
        payload.put("rejectedCsv", parsed.rejectedCsv);
        return payload;
    }

    private ValidationResult parseAndValidate(String userId, String csvContent) {
        if (ValidationUtil.isBlank(csvContent)) {
            throw new IllegalArgumentException("CSV content is empty.");
        }

        String[] rawLines = csvContent.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        List<String> nonEmptyLines = new ArrayList<>();
        for (String line : rawLines) {
            if (!line.isBlank()) nonEmptyLines.add(line);
        }
        if (nonEmptyLines.isEmpty()) {
            throw new IllegalArgumentException("CSV file has no content.");
        }

        List<String> headerCols = CsvUtil.parseLine(nonEmptyLines.get(0));
        if (headerCols.size() < REQUIRED_COLUMNS.size()) {
            throw new IllegalArgumentException("Invalid CSV header. Expected columns: " + String.join(", ", REQUIRED_COLUMNS));
        }
        for (int i = 0; i < REQUIRED_COLUMNS.size(); i++) {
            String actual = headerCols.get(i).trim();
            if (!REQUIRED_COLUMNS.get(i).equalsIgnoreCase(actual)) {
                throw new IllegalArgumentException("Missing or mismatched column '" + REQUIRED_COLUMNS.get(i) + "' at position " + (i + 1) + ".");
            }
        }

        // Build family member lookup by normalized name
        Map<String, FamilyMember> familyByName = new HashMap<>();
        for (FamilyMember fm : familyRepository.findAllByUserId(userId)) {
            familyByName.put(MedicineService.normalizeKey(fm.getName()), fm);
        }

        // Build existing medicine duplicate keys
        Set<String> existingKeys = new HashSet<>();
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            existingKeys.add(dupKey(m.getName(), m.getBatchNumber()));
        }
        Set<String> seenInCsv = new HashSet<>();

        List<ParsedRow> parsedRows = new ArrayList<>();
        int validCount = 0;
        int invalidCount = 0;
        int duplicateCount = 0;

        List<List<String>> rejectedRowsForCsv = new ArrayList<>();

        for (int i = 1; i < nonEmptyLines.size(); i++) {
            int rowNumber = i + 1;
            List<String> cols = CsvUtil.parseLine(nonEmptyLines.get(i));
            ParsedRow row = new ParsedRow();
            row.rowNumber = rowNumber;

            if (cols.size() < 7) {
                row.valid = false;
                row.errors.add("Malformed CSV row: insufficient columns.");
                invalidCount++;
                parsedRows.add(row);
                rejectedRowsForCsv.add(buildRejectedCsvRow(cols, String.join("; ", row.errors)));
                continue;
            }

            row.medicineName = getCol(cols, 0);
            row.category = getCol(cols, 1);
            row.familyMemberName = getCol(cols, 2);
            row.batchNumber = getCol(cols, 3);
            row.rawQuantity = getCol(cols, 4);
            row.rawMinimumStock = getCol(cols, 5);
            row.expiryDate = getCol(cols, 6);
            row.purchaseDate = getCol(cols, 7);
            row.notes = getCol(cols, 8);

            if (ValidationUtil.isBlank(row.medicineName)) {
                row.errors.add("medicineName is required");
            }
            if (ValidationUtil.isBlank(row.category)) {
                row.errors.add("category is required");
            }

            // Positive quantity (> 0)
            Integer qty = parseIntStrict(row.rawQuantity);
            if (qty == null || qty <= 0) {
                row.errors.add("quantity must be a positive integer");
            } else {
                row.quantity = qty;
            }

            // Valid minimumStock (>= 0)
            Integer min = parseIntStrict(row.rawMinimumStock);
            if (min == null || min < 0) {
                row.errors.add("minimumStock must be 0 or greater");
            } else {
                row.minimumStock = min;
            }

            // Valid expiryDate
            if (DateUtil.parseDate(row.expiryDate) == null) {
                row.errors.add("expiryDate must be YYYY-MM-DD");
            }

            // Valid optional purchaseDate
            if (!ValidationUtil.isBlank(row.purchaseDate) && DateUtil.parseDate(row.purchaseDate) == null) {
                row.errors.add("purchaseDate must be YYYY-MM-DD");
            }

            // Existing family member check
            if (!ValidationUtil.isBlank(row.familyMemberName)
                    && !"general household".equalsIgnoreCase(row.familyMemberName.trim())) {
                FamilyMember fm = familyByName.get(MedicineService.normalizeKey(row.familyMemberName));
                if (fm == null) {
                    row.errors.add("familyMember '" + row.familyMemberName + "' does not exist");
                } else {
                    row.resolvedFamilyId = fm.getId();
                }
            } else {
                row.resolvedFamilyId = "";
            }

            row.valid = row.errors.isEmpty();
            if (row.valid) {
                String key = dupKey(row.medicineName, row.batchNumber);
                if (existingKeys.contains(key) || seenInCsv.contains(key)) {
                    row.duplicate = true;
                    duplicateCount++;
                }
                seenInCsv.add(key);
                validCount++;
            } else {
                invalidCount++;
                rejectedRowsForCsv.add(buildRejectedCsvRow(cols, String.join("; ", row.errors)));
            }
            parsedRows.add(row);
        }

        String rejectedCsv = "";
        if (!rejectedRowsForCsv.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            List<String> rejHeaders = new ArrayList<>(REQUIRED_COLUMNS);
            rejHeaders.add("validationErrors");
            sb.append(CsvUtil.formatRow(rejHeaders)).append("\r\n");
            for (List<String> r : rejectedRowsForCsv) {
                sb.append(CsvUtil.formatRow(r)).append("\r\n");
            }
            rejectedCsv = sb.toString();
        }

        return new ValidationResult(parsedRows, validCount, invalidCount, duplicateCount, rejectedCsv);
    }

    private List<String> buildRejectedCsvRow(List<String> cols, String errorMsg) {
        List<String> row = new ArrayList<>(REQUIRED_COLUMNS.size() + 1);
        for (int i = 0; i < REQUIRED_COLUMNS.size(); i++) {
            row.add(CsvUtil.sanitizeForExport(getCol(cols, i)));
        }
        row.add(CsvUtil.sanitizeForExport(errorMsg));
        return row;
    }

    private String getCol(List<String> cols, int idx) {
        return idx < cols.size() ? cols.get(idx).trim() : "";
    }

    private Integer parseIntStrict(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String dupKey(String name, String batch) {
        return MedicineService.normalizeKey(name) + "::" + MedicineService.normalizeKey(batch);
    }

    private static final class ParsedRow {
        int rowNumber;
        String medicineName = "";
        String category = "";
        String familyMemberName = "";
        String resolvedFamilyId = "";
        String batchNumber = "";
        String rawQuantity = "";
        String rawMinimumStock = "";
        int quantity;
        int minimumStock;
        String expiryDate = "";
        String purchaseDate = "";
        String notes = "";
        boolean valid;
        boolean duplicate;
        final List<String> errors = new ArrayList<>();
    }

    private record ValidationResult(
            List<ParsedRow> rows,
            int validCount,
            int invalidCount,
            int duplicateCount,
            String rejectedCsv
    ) {}
}
