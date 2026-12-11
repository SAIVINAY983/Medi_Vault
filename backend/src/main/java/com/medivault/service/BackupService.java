package com.medivault.service;

import com.medivault.model.FamilyMember;
import com.medivault.model.Medicine;
import com.medivault.model.RefillRecord;
import com.medivault.repository.FamilyRepository;
import com.medivault.repository.MedicineRepository;
import com.medivault.repository.RefillRepository;
import com.medivault.util.CsvUtil;
import com.medivault.util.DateUtil;
import com.medivault.util.ValidationUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles user-isolated Backup export and transactional Restore.
 */
public class BackupService {
    private static final String MARKER = "# MEDIVAULT_BACKUP_V1";
    private static final List<String> FAMILY_HEADERS = List.of("id", "name", "relationship", "notes");
    private static final List<String> MEDICINE_HEADERS = List.of(
            "id", "name", "category", "familyMemberId", "batchNumber",
            "quantity", "minThreshold", "expiryDate", "purchaseDate", "notes", "lastRefillDate", "createdAt"
    );
    private static final List<String> REFILL_HEADERS = List.of(
            "id", "medicineId", "previousQuantity", "newQuantity", "addedUnits", "refillDate", "notes"
    );

    private final MedicineRepository medicineRepository;
    private final FamilyRepository familyRepository;
    private final RefillRepository refillRepository;
    private final MedicineService medicineService;
    private final ActivityService activityService;

    public BackupService(
            MedicineRepository medicineRepository,
            FamilyRepository familyRepository,
            RefillRepository refillRepository,
            MedicineService medicineService,
            ActivityService activityService) {
        this.medicineRepository = medicineRepository;
        this.familyRepository = familyRepository;
        this.refillRepository = refillRepository;
        this.medicineService = medicineService;
        this.activityService = activityService;
    }

    public String exportBackup(String userId) {
        StringBuilder sb = new StringBuilder();
        sb.append(MARKER).append("\r\n");
        sb.append("# GENERATED_AT:").append(Instant.now().toString()).append("\r\n");

        sb.append("[FAMILY_MEMBERS]\r\n");
        sb.append(CsvUtil.formatRow(FAMILY_HEADERS)).append("\r\n");
        for (FamilyMember fm : familyRepository.findAllByUserId(userId)) {
            sb.append(CsvUtil.formatRow(List.of(
                    fm.getId(),
                    CsvUtil.sanitizeForExport(fm.getName()),
                    CsvUtil.sanitizeForExport(fm.getRelationship()),
                    CsvUtil.sanitizeForExport(fm.getNotes())
            ))).append("\r\n");
        }

        sb.append("[MEDICINES]\r\n");
        sb.append(CsvUtil.formatRow(MEDICINE_HEADERS)).append("\r\n");
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            sb.append(CsvUtil.formatRow(List.of(
                    m.getId(),
                    CsvUtil.sanitizeForExport(m.getName()),
                    CsvUtil.sanitizeForExport(m.getCategory()),
                    m.getFamilyMemberId(),
                    CsvUtil.sanitizeForExport(m.getBatchNumber()),
                    String.valueOf(m.getQuantity()),
                    String.valueOf(m.getMinThreshold()),
                    DateUtil.formatDate(m.getExpiryDate()),
                    DateUtil.formatDate(m.getPurchaseDate()),
                    CsvUtil.sanitizeForExport(m.getNotes()),
                    DateUtil.formatDate(m.getLastRefillDate()),
                    m.getCreatedAt()
            ))).append("\r\n");
        }

        sb.append("[REFILL_HISTORY]\r\n");
        sb.append(CsvUtil.formatRow(REFILL_HEADERS)).append("\r\n");
        for (RefillRecord r : refillRepository.findAllByUserId(userId)) {
            sb.append(CsvUtil.formatRow(List.of(
                    r.getId(),
                    r.getMedicineId(),
                    String.valueOf(r.getPreviousQuantity()),
                    String.valueOf(r.getNewQuantity()),
                    String.valueOf(r.getAddedUnits()),
                    r.getRefillDate(),
                    CsvUtil.sanitizeForExport(r.getNotes())
            ))).append("\r\n");
        }

        return sb.toString();
    }

    public Map<String, Object> previewBackup(String userId, String backupContent) {
        ParsedBackup parsed = parseAndValidate(backupContent);

        List<Map<String, Object>> duplicates = new ArrayList<>();
        List<Map<String, Object>> medPreviews = new ArrayList<>();

        for (BackupMedicine bm : parsed.medicines) {
            Medicine existing = medicineService.findDuplicate(userId, bm.name, bm.batchNumber);
            boolean isDup = existing != null;
            if (isDup) {
                duplicates.add(existing.toMap(medicineService.resolveFamilyName(userId, existing.getFamilyMemberId())));
            }
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("name", bm.name);
            preview.put("category", bm.category);
            preview.put("batchNumber", bm.batchNumber);
            preview.put("quantity", bm.quantity);
            preview.put("expiryDate", bm.expiryDate);
            preview.put("duplicate", isDup);
            medPreviews.add(preview);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generatedAt", parsed.generatedAt);
        result.put("familyCount", parsed.familyMembers.size());
        result.put("medicineCount", parsed.medicines.size());
        result.put("refillCount", parsed.refills.size());
        result.put("duplicateCount", duplicates.size());
        result.put("duplicates", duplicates);
        result.put("medicinesPreview", medPreviews);
        return result;
    }

    public synchronized Map<String, Object> restoreBackup(
            String userId,
            String backupContent,
            String mode,
            boolean allowDuplicates) {
        // 1. Validate complete backup BEFORE mutating any existing data
        ParsedBackup parsed = parseAndValidate(backupContent);
        boolean replaceMode = "replace".equalsIgnoreCase(mode);

        // 2. Snapshot current user data for rollback safety
        List<FamilyMember> prevFamily = new ArrayList<>(familyRepository.findAllByUserId(userId));
        List<Medicine> prevMeds = new ArrayList<>(medicineRepository.findAllByUserId(userId));
        List<RefillRecord> prevRefills = new ArrayList<>(refillRepository.findAllByUserId(userId));

        try {
            if (replaceMode) {
                for (Medicine m : prevMeds) {
                    medicineRepository.delete(m.getId());
                    refillRepository.deleteByMedicine(userId, m.getId());
                }
                for (FamilyMember fm : prevFamily) {
                    familyRepository.delete(fm.getId());
                }
            }

            // Map old family IDs -> new/existing family IDs
            Map<String, FamilyMember> existingFamilyByName = new HashMap<>();
            if (!replaceMode) {
                for (FamilyMember fm : familyRepository.findAllByUserId(userId)) {
                    existingFamilyByName.put(MedicineService.normalizeKey(fm.getName()), fm);
                }
            }

            Map<String, String> familyIdMap = new HashMap<>();
            int restoredFamily = 0;
            for (BackupFamily bf : parsed.familyMembers) {
                FamilyMember match = existingFamilyByName.get(MedicineService.normalizeKey(bf.name));
                if (match != null) {
                    familyIdMap.put(bf.oldId, match.getId());
                } else {
                    String newId = UUID.randomUUID().toString();
                    FamilyMember fm = new FamilyMember(newId, userId, bf.name, bf.relationship, bf.notes);
                    familyRepository.save(fm);
                    familyIdMap.put(bf.oldId, newId);
                    existingFamilyByName.put(MedicineService.normalizeKey(bf.name), fm);
                    restoredFamily++;
                }
            }

            // Restore medicines
            Map<String, String> medicineIdMap = new HashMap<>();
            int restoredMedicines = 0;
            int skippedDuplicates = 0;

            for (BackupMedicine bm : parsed.medicines) {
                if (!replaceMode && !allowDuplicates && medicineService.findDuplicate(userId, bm.name, bm.batchNumber) != null) {
                    skippedDuplicates++;
                    continue;
                }
                String newMedId = UUID.randomUUID().toString();
                String mappedFamilyId = bm.oldFamilyMemberId.isEmpty() ? "" : familyIdMap.getOrDefault(bm.oldFamilyMemberId, "");
                Medicine m = new Medicine(
                        newMedId,
                        userId,
                        bm.name,
                        bm.category,
                        mappedFamilyId,
                        bm.batchNumber,
                        bm.quantity,
                        bm.minThreshold,
                        DateUtil.parseDate(bm.expiryDate),
                        DateUtil.parseDate(bm.purchaseDate),
                        bm.notes,
                        DateUtil.parseDate(bm.lastRefillDate),
                        bm.createdAt.isEmpty() ? Instant.now().toString() : bm.createdAt
                );
                medicineRepository.save(m);
                medicineIdMap.put(bm.oldId, newMedId);
                restoredMedicines++;
            }

            // Restore refill history for restored medicines
            int restoredRefills = 0;
            for (BackupRefill br : parsed.refills) {
                String newMedId = medicineIdMap.get(br.oldMedicineId);
                if (newMedId == null) continue;
                refillRepository.add(new RefillRecord(
                        UUID.randomUUID().toString(),
                        userId,
                        newMedId,
                        br.previousQuantity,
                        br.newQuantity,
                        br.addedUnits,
                        br.refillDate,
                        br.notes
                ));
                restoredRefills++;
            }

            medicineService.refreshPriorityQueue(userId);
            activityService.log(
                    userId,
                    "BACKUP_RESTORED",
                    "",
                    "",
                    "Restored backup (" + (replaceMode ? "replace" : "merge") + "): "
                            + restoredMedicines + " medicine(s), " + restoredFamily + " family member(s)",
                    "",
                    String.valueOf(restoredMedicines)
            );

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("mode", replaceMode ? "replace" : "merge");
            result.put("restoredFamily", restoredFamily);
            result.put("restoredMedicines", restoredMedicines);
            result.put("restoredRefills", restoredRefills);
            result.put("skippedDuplicates", skippedDuplicates);
            return result;
        } catch (Exception e) {
            // Rollback on failure
            rollbackUserState(userId, prevFamily, prevMeds, prevRefills);
            throw new IllegalStateException("Restore failed and was rolled back: " + e.getMessage(), e);
        }
    }

    private void rollbackUserState(
            String userId,
            List<FamilyMember> prevFamily,
            List<Medicine> prevMeds,
            List<RefillRecord> prevRefills) {
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            medicineRepository.delete(m.getId());
            refillRepository.deleteByMedicine(userId, m.getId());
        }
        for (FamilyMember fm : familyRepository.findAllByUserId(userId)) {
            familyRepository.delete(fm.getId());
        }
        for (FamilyMember fm : prevFamily) {
            familyRepository.save(fm);
        }
        for (Medicine m : prevMeds) {
            medicineRepository.save(m);
        }
        for (RefillRecord r : prevRefills) {
            refillRepository.add(r);
        }
        medicineService.refreshPriorityQueue(userId);
    }

    private ParsedBackup parseAndValidate(String content) {
        if (ValidationUtil.isBlank(content)) {
            throw new IllegalArgumentException("Backup file is empty.");
        }
        String[] lines = content.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        if (lines.length < 4 || !MARKER.equals(lines[0].trim())) {
            throw new IllegalArgumentException("Invalid backup format: missing MEDIVAULT_BACKUP_V1 header.");
        }

        String generatedAt = "";
        String section = "";
        boolean expectHeader = false;
        boolean sawFamily = false;
        boolean sawMedicines = false;
        boolean sawRefills = false;

        List<BackupFamily> families = new ArrayList<>();
        List<BackupMedicine> medicines = new ArrayList<>();
        List<BackupRefill> refills = new ArrayList<>();

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.isBlank()) continue;
            String trimmed = line.trim();

            if (trimmed.startsWith("# GENERATED_AT:")) {
                generatedAt = trimmed.substring("# GENERATED_AT:".length()).trim();
                continue;
            }
            if ("[FAMILY_MEMBERS]".equals(trimmed)) {
                section = "FAMILY";
                sawFamily = true;
                expectHeader = true;
                continue;
            }
            if ("[MEDICINES]".equals(trimmed)) {
                section = "MEDICINES";
                sawMedicines = true;
                expectHeader = true;
                continue;
            }
            if ("[REFILL_HISTORY]".equals(trimmed)) {
                section = "REFILLS";
                sawRefills = true;
                expectHeader = true;
                continue;
            }

            List<String> cols = CsvUtil.parseLine(line);
            if (expectHeader) {
                expectHeader = false;
                validateSectionHeader(section, cols);
                continue;
            }

            switch (section) {
                case "FAMILY" -> families.add(parseFamilyRow(cols, i + 1));
                case "MEDICINES" -> medicines.add(parseMedicineRow(cols, i + 1));
                case "REFILLS" -> refills.add(parseRefillRow(cols, i + 1));
                default -> throw new IllegalArgumentException("Unexpected content outside section at line " + (i + 1));
            }
        }

        if (!sawFamily || !sawMedicines || !sawRefills) {
            throw new IllegalArgumentException("Malformed backup: missing required sections.");
        }

        return new ParsedBackup(generatedAt, families, medicines, refills);
    }

    private void validateSectionHeader(String section, List<String> cols) {
        List<String> expected = switch (section) {
            case "FAMILY" -> FAMILY_HEADERS;
            case "MEDICINES" -> MEDICINE_HEADERS;
            case "REFILLS" -> REFILL_HEADERS;
            default -> throw new IllegalArgumentException("Unknown backup section.");
        };
        if (cols.size() < expected.size()) {
            throw new IllegalArgumentException("Invalid column headers in " + section + " section.");
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!expected.get(i).equalsIgnoreCase(cols.get(i).trim())) {
                throw new IllegalArgumentException("Invalid column '" + cols.get(i) + "' in " + section + " section.");
            }
        }
    }

    private BackupFamily parseFamilyRow(List<String> cols, int lineNo) {
        if (cols.size() < 4) throw new IllegalArgumentException("Malformed family row at line " + lineNo);
        String id = cols.get(0).trim();
        String name = stripExportQuote(cols.get(1).trim());
        String rel = stripExportQuote(cols.get(2).trim());
        String notes = stripExportQuote(cols.get(3).trim());
        if (name.isEmpty() || rel.isEmpty()) {
            throw new IllegalArgumentException("Missing family member name or relationship at line " + lineNo);
        }
        return new BackupFamily(id, name, rel, notes);
    }

    private BackupMedicine parseMedicineRow(List<String> cols, int lineNo) {
        if (cols.size() < 12) throw new IllegalArgumentException("Malformed medicine row at line " + lineNo);
        String id = cols.get(0).trim();
        String name = stripExportQuote(cols.get(1).trim());
        String category = stripExportQuote(cols.get(2).trim());
        String familyId = cols.get(3).trim();
        String batch = stripExportQuote(cols.get(4).trim());
        int qty = parseNonNegativeInt(cols.get(5), "quantity", lineNo);
        int min = parseNonNegativeInt(cols.get(6), "minThreshold", lineNo);
        String expiry = cols.get(7).trim();
        String purchase = cols.get(8).trim();
        String notes = stripExportQuote(cols.get(9).trim());
        String lastRefill = cols.get(10).trim();
        String createdAt = cols.get(11).trim();

        if (name.isEmpty() || category.isEmpty()) {
            throw new IllegalArgumentException("Missing medicine name or category at line " + lineNo);
        }
        LocalDate expDate = DateUtil.parseDate(expiry);
        if (expDate == null) {
            throw new IllegalArgumentException("Invalid expiry date at line " + lineNo);
        }
        if (!purchase.isEmpty() && DateUtil.parseDate(purchase) == null) {
            throw new IllegalArgumentException("Invalid purchase date at line " + lineNo);
        }
        if (!lastRefill.isEmpty() && DateUtil.parseDate(lastRefill) == null) {
            throw new IllegalArgumentException("Invalid lastRefillDate at line " + lineNo);
        }
        return new BackupMedicine(id, name, category, familyId, batch, qty, min, expiry, purchase, notes, lastRefill, createdAt);
    }

    private BackupRefill parseRefillRow(List<String> cols, int lineNo) {
        if (cols.size() < 7) throw new IllegalArgumentException("Malformed refill row at line " + lineNo);
        String medId = cols.get(1).trim();
        int prev = parseNonNegativeInt(cols.get(2), "previousQuantity", lineNo);
        int next = parseNonNegativeInt(cols.get(3), "newQuantity", lineNo);
        int added;
        try {
            added = Integer.parseInt(cols.get(4).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid addedUnits at line " + lineNo);
        }
        String refillDate = cols.get(5).trim();
        String notes = stripExportQuote(cols.get(6).trim());
        return new BackupRefill(medId, prev, next, added, refillDate, notes);
    }

    private int parseNonNegativeInt(String raw, String field, int lineNo) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < 0) throw new IllegalArgumentException(field + " cannot be negative at line " + lineNo);
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + field + " at line " + lineNo);
        }
    }

    private String stripExportQuote(String s) {
        if (s.length() > 1 && s.charAt(0) == '\'') {
            char second = s.charAt(1);
            if (second == '=' || second == '+' || second == '-' || second == '@' || second == '\t' || second == '\r') {
                return s.substring(1);
            }
        }
        return s;
    }

    private record BackupFamily(String oldId, String name, String relationship, String notes) {}
    private record BackupMedicine(
            String oldId, String name, String category, String oldFamilyMemberId, String batchNumber,
            int quantity, int minThreshold, String expiryDate, String purchaseDate,
            String notes, String lastRefillDate, String createdAt) {}
    private record BackupRefill(String oldMedicineId, int previousQuantity, int newQuantity, int addedUnits, String refillDate, String notes) {}
    private record ParsedBackup(String generatedAt, List<BackupFamily> familyMembers, List<BackupMedicine> medicines, List<BackupRefill> refills) {}
}
