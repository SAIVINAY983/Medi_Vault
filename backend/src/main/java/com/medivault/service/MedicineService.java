package com.medivault.service;

import com.medivault.model.FamilyMember;
import com.medivault.model.Medicine;
import com.medivault.model.RefillRecord;
import com.medivault.repository.FamilyRepository;
import com.medivault.repository.MedicineRepository;
import com.medivault.repository.RefillRepository;
import com.medivault.util.DateUtil;
import com.medivault.util.ValidationUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * Core business logic for Medicine inventory, HashMap lookup, PriorityQueue expiry monitoring, and refill tracking.
 */
public class MedicineService {
    private static final Comparator<Medicine> EXPIRY_COMPARATOR =
            Comparator.comparing(Medicine::getExpiryDate).thenComparing(Medicine::getName, String.CASE_INSENSITIVE_ORDER);

    private final MedicineRepository medicineRepository;
    private final FamilyRepository familyRepository;
    private final RefillRepository refillRepository;
    private final ActivityService activityService;
    private final Map<String, PriorityQueue<Medicine>> userExpiryQueues = new HashMap<>();

    public MedicineService(
            MedicineRepository medicineRepository,
            FamilyRepository familyRepository,
            RefillRepository refillRepository,
            ActivityService activityService) {
        this.medicineRepository = medicineRepository;
        this.familyRepository = familyRepository;
        this.refillRepository = refillRepository;
        this.activityService = activityService;
    }

    public static class DuplicateMedicineException extends RuntimeException {
        private final Map<String, Object> existingMedicine;

        public DuplicateMedicineException(String message, Map<String, Object> existingMedicine) {
            super(message);
            this.existingMedicine = existingMedicine;
        }

        public Map<String, Object> getExistingMedicine() {
            return existingMedicine;
        }
    }

    /**
     * Refreshes the PriorityQueue for a given user whenever records are added, edited, or deleted.
     */
    public synchronized PriorityQueue<Medicine> refreshPriorityQueue(String userId) {
        PriorityQueue<Medicine> pq = new PriorityQueue<>(EXPIRY_COMPARATOR);
        pq.addAll(medicineRepository.findAllByUserId(userId));
        userExpiryQueues.put(userId, pq);
        return pq;
    }

    /**
     * Returns medicines ordered by earliest expiry date by polling a copy of the user's PriorityQueue.
     */
    public synchronized List<Medicine> getMedicinesPrioritizedByExpiry(String userId) {
        PriorityQueue<Medicine> pq = userExpiryQueues.get(userId);
        if (pq == null) {
            pq = refreshPriorityQueue(userId);
        }
        PriorityQueue<Medicine> copy = new PriorityQueue<>(EXPIRY_COMPARATOR);
        copy.addAll(pq);
        List<Medicine> ordered = new ArrayList<>(copy.size());
        while (!copy.isEmpty()) {
            ordered.add(copy.poll());
        }
        return ordered;
    }

    public List<Map<String, Object>> listMedicines(String userId, String search, String category, String familyMemberId, String sort) {
        List<Medicine> base = getMedicinesPrioritizedByExpiry(userId);
        List<Medicine> filtered = new ArrayList<>();

        String searchLower = search == null ? "" : search.trim().toLowerCase();
        String catFilter = category == null ? "" : category.trim();
        String famFilter = familyMemberId == null ? "" : familyMemberId.trim();

        for (Medicine m : base) {
            if (!searchLower.isEmpty()) {
                boolean matchesName = m.getName().toLowerCase().contains(searchLower);
                boolean matchesBatch = m.getBatchNumber().toLowerCase().contains(searchLower);
                if (!matchesName && !matchesBatch) continue;
            }
            if (!catFilter.isEmpty() && !m.getCategory().equalsIgnoreCase(catFilter)) {
                continue;
            }
            if (!famFilter.isEmpty()) {
                if ("general".equalsIgnoreCase(famFilter)) {
                    if (!m.getFamilyMemberId().isEmpty()) continue;
                } else if (!m.getFamilyMemberId().equals(famFilter)) {
                    continue;
                }
            }
            filtered.add(m);
        }

        if ("expiryDesc".equalsIgnoreCase(sort)) {
            filtered.sort(EXPIRY_COMPARATOR.reversed());
        } else if ("nameAsc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Medicine::getName, String.CASE_INSENSITIVE_ORDER));
        } else if ("qtyAsc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparingInt(Medicine::getQuantity));
        }

        List<Map<String, Object>> result = new ArrayList<>(filtered.size());
        for (Medicine m : filtered) {
            result.add(m.toMap(resolveFamilyName(userId, m.getFamilyMemberId())));
        }
        return result;
    }

    public Map<String, Object> getMedicineDetail(String userId, String medicineId) {
        Medicine m = requireOwnedMedicine(userId, medicineId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("medicine", m.toMap(resolveFamilyName(userId, m.getFamilyMemberId())));
        List<Map<String, Object>> history = new ArrayList<>();
        for (RefillRecord r : refillRepository.findByMedicine(userId, medicineId)) {
            history.add(r.toMap());
        }
        detail.put("refillHistory", history);
        return detail;
    }

    public Medicine findDuplicate(String userId, String name, String batchNumber) {
        String normName = normalizeKey(name);
        String normBatch = normalizeKey(batchNumber);
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            if (normalizeKey(m.getName()).equals(normName)
                    && normalizeKey(m.getBatchNumber()).equals(normBatch)) {
                return m;
            }
        }
        return null;
    }

    public static String normalizeKey(String value) {
        if (value == null) return "";
        return value.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    public Map<String, Object> createMedicine(
            String userId,
            String name,
            String category,
            String familyMemberId,
            String batchNumber,
            Integer quantity,
            Integer minThreshold,
            String expiryDateStr,
            String purchaseDateStr,
            String notes) {
        return createMedicine(userId, name, category, familyMemberId, batchNumber,
                quantity, minThreshold, expiryDateStr, purchaseDateStr, notes, false, true);
    }

    public Map<String, Object> createMedicine(
            String userId,
            String name,
            String category,
            String familyMemberId,
            String batchNumber,
            Integer quantity,
            Integer minThreshold,
            String expiryDateStr,
            String purchaseDateStr,
            String notes,
            boolean allowDuplicate,
            boolean logActivity) {
        validateMedicineFields(userId, name, category, familyMemberId, quantity, minThreshold, expiryDateStr);

        if (!allowDuplicate) {
            Medicine dup = findDuplicate(userId, name, batchNumber);
            if (dup != null) {
                throw new DuplicateMedicineException(
                        "A medicine with this name and batch number already exists in your vault.",
                        dup.toMap(resolveFamilyName(userId, dup.getFamilyMemberId()))
                );
            }
        }

        LocalDate expiryDate = DateUtil.parseDate(expiryDateStr);
        LocalDate purchaseDate = DateUtil.parseDate(purchaseDateStr);
        String id = UUID.randomUUID().toString();
        LocalDate initialRefillDate = purchaseDate != null ? purchaseDate : LocalDate.now();

        Medicine m = new Medicine(
                id,
                userId,
                name.trim(),
                category.trim(),
                ValidationUtil.safeTrim(familyMemberId),
                ValidationUtil.safeTrim(batchNumber),
                quantity,
                minThreshold,
                expiryDate,
                purchaseDate,
                ValidationUtil.safeTrim(notes),
                initialRefillDate,
                Instant.now().toString()
        );

        medicineRepository.save(m);
        refreshPriorityQueue(userId);

        // Log initial stock entry
        refillRepository.add(new RefillRecord(
                UUID.randomUUID().toString(),
                userId,
                m.getId(),
                0,
                quantity,
                quantity,
                DateUtil.formatDate(initialRefillDate),
                "Initial inventory entry"
        ));

        if (logActivity) {
            activityService.log(
                    userId,
                    "MEDICINE_ADDED",
                    m.getId(),
                    m.getName(),
                    "Added " + m.getName() + " (Qty: " + quantity + ", Exp: " + expiryDateStr + ")",
                    "",
                    String.valueOf(quantity)
            );
        }

        return m.toMap(resolveFamilyName(userId, m.getFamilyMemberId()));
    }

    public Map<String, Object> updateMedicine(
            String userId,
            String medicineId,
            String name,
            String category,
            String familyMemberId,
            String batchNumber,
            Integer quantity,
            Integer minThreshold,
            String expiryDateStr,
            String purchaseDateStr,
            String notes,
            String refillDateStr,
            String refillNotes) {
        Medicine existing = requireOwnedMedicine(userId, medicineId);

        String nextName = name != null ? name : existing.getName();
        String nextCategory = category != null ? category : existing.getCategory();
        String nextFamilyId = familyMemberId != null ? familyMemberId : existing.getFamilyMemberId();
        int nextQty = quantity != null ? quantity : existing.getQuantity();
        int nextMin = minThreshold != null ? minThreshold : existing.getMinThreshold();
        String nextExpiryStr = expiryDateStr != null ? expiryDateStr : DateUtil.formatDate(existing.getExpiryDate());

        validateMedicineFields(userId, nextName, nextCategory, nextFamilyId, nextQty, nextMin, nextExpiryStr);

        int prevQty = existing.getQuantity();
        existing.setName(nextName.trim());
        existing.setCategory(nextCategory.trim());
        existing.setFamilyMemberId(ValidationUtil.safeTrim(nextFamilyId));
        if (batchNumber != null) existing.setBatchNumber(batchNumber.trim());
        existing.setQuantity(nextQty);
        existing.setMinThreshold(nextMin);
        existing.setExpiryDate(DateUtil.parseDate(nextExpiryStr));
        if (purchaseDateStr != null) existing.setPurchaseDate(DateUtil.parseDate(purchaseDateStr));
        if (notes != null) existing.setNotes(notes.trim());

        if (nextQty != prevQty) {
            LocalDate refillDate = DateUtil.parseDate(refillDateStr);
            if (refillDate == null) refillDate = LocalDate.now();
            existing.setLastRefillDate(refillDate);

            String note = !ValidationUtil.isBlank(refillNotes)
                    ? refillNotes.trim()
                    : (nextQty > prevQty ? "Stock replenished" : "Stock adjusted");

            refillRepository.add(new RefillRecord(
                    UUID.randomUUID().toString(),
                    userId,
                    existing.getId(),
                    prevQty,
                    nextQty,
                    nextQty - prevQty,
                    DateUtil.formatDate(refillDate),
                    note
            ));
        }

        medicineRepository.save(existing);
        refreshPriorityQueue(userId);

        if (nextQty > prevQty) {
            activityService.log(userId, "MEDICINE_REFILLED", existing.getId(), existing.getName(),
                    "Refilled " + existing.getName() + " from " + prevQty + " to " + nextQty,
                    String.valueOf(prevQty), String.valueOf(nextQty));
        } else if (nextQty < prevQty) {
            activityService.log(userId, "QUANTITY_UPDATED", existing.getId(), existing.getName(),
                    "Updated quantity of " + existing.getName() + " from " + prevQty + " to " + nextQty,
                    String.valueOf(prevQty), String.valueOf(nextQty));
        } else {
            activityService.log(userId, "MEDICINE_EDITED", existing.getId(), existing.getName(),
                    "Edited details for " + existing.getName(), "", "");
        }

        return existing.toMap(resolveFamilyName(userId, existing.getFamilyMemberId()));
    }

    public void deleteMedicine(String userId, String medicineId) {
        Medicine existing = requireOwnedMedicine(userId, medicineId);
        medicineRepository.delete(medicineId);
        refillRepository.deleteByMedicine(userId, medicineId);
        refreshPriorityQueue(userId);
        activityService.log(userId, "MEDICINE_DELETED", existing.getId(), existing.getName(),
                "Permanently deleted " + existing.getName() + " from vault",
                String.valueOf(existing.getQuantity()), "0");
    }

    public List<Map<String, Object>> listArchivedMedicines(String userId) {
        List<Medicine> archived = medicineRepository.findArchivedByUserId(userId);
        archived.sort(Comparator.comparing(Medicine::getArchivedAt).reversed());
        List<Map<String, Object>> result = new ArrayList<>(archived.size());
        for (Medicine m : archived) {
            result.add(m.toMap(resolveFamilyName(userId, m.getFamilyMemberId())));
        }
        return result;
    }

    public Map<String, Object> archiveMedicine(String userId, String medicineId) {
        Medicine existing = requireOwnedMedicine(userId, medicineId);
        if (existing.isArchived()) {
            throw new IllegalArgumentException("Medicine is already archived.");
        }
        existing.setArchived(true);
        existing.setArchivedAt(Instant.now().toString());
        medicineRepository.save(existing);
        refreshPriorityQueue(userId);
        activityService.log(userId, "MEDICINE_ARCHIVED", existing.getId(), existing.getName(),
                "Archived " + existing.getName(), "Active", "Archived");
        return existing.toMap(resolveFamilyName(userId, existing.getFamilyMemberId()));
    }

    public Map<String, Object> restoreMedicine(String userId, String medicineId) {
        Medicine existing = requireOwnedMedicine(userId, medicineId);
        if (!existing.isArchived()) {
            throw new IllegalArgumentException("Medicine is not archived.");
        }
        existing.setArchived(false);
        existing.setArchivedAt("");
        medicineRepository.save(existing);
        refreshPriorityQueue(userId);
        activityService.log(userId, "MEDICINE_RESTORED", existing.getId(), existing.getName(),
                "Restored " + existing.getName() + " from archive", "Archived", "Active");
        return existing.toMap(resolveFamilyName(userId, existing.getFamilyMemberId()));
    }

    public Medicine requireOwnedMedicine(String userId, String medicineId) {
        Medicine m = medicineRepository.findById(medicineId);
        if (m == null || !m.getUserId().equals(userId)) {
            throw new SecurityException("Medicine not found.");
        }
        return m;
    }

    public String resolveFamilyName(String userId, String familyMemberId) {
        if (familyMemberId == null || familyMemberId.isEmpty()) {
            return "General Household";
        }
        FamilyMember fm = familyRepository.findById(familyMemberId);
        if (fm != null && fm.getUserId().equals(userId)) {
            return fm.getName();
        }
        return "General Household";
    }

    private void validateMedicineFields(
            String userId,
            String name,
            String category,
            String familyMemberId,
            Integer quantity,
            Integer minThreshold,
            String expiryDateStr) {
        if (ValidationUtil.isBlank(name)) {
            throw new IllegalArgumentException("Medicine name is required.");
        }
        if (ValidationUtil.isBlank(category)) {
            throw new IllegalArgumentException("Category is required.");
        }
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("Available quantity must be 0 or greater.");
        }
        if (minThreshold == null || minThreshold < 0) {
            throw new IllegalArgumentException("Minimum stock threshold must be 0 or greater.");
        }
        if (DateUtil.parseDate(expiryDateStr) == null) {
            throw new IllegalArgumentException("Valid expiry date (YYYY-MM-DD) is required.");
        }
        if (!ValidationUtil.isBlank(familyMemberId)) {
            FamilyMember fm = familyRepository.findById(familyMemberId.trim());
            if (fm == null || !fm.getUserId().equals(userId)) {
                throw new IllegalArgumentException("Selected family member does not exist.");
            }
        }
    }
}
