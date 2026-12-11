package com.medivault.service;

import com.medivault.model.Medicine;
import com.medivault.model.RefillRecord;
import com.medivault.repository.MedicineRepository;
import com.medivault.repository.RefillRepository;
import com.medivault.util.DateUtil;
import com.medivault.util.ValidationUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Manages detailed medicine purchase and replenishment history.
 */
public class PurchaseService {
    private final RefillRepository refillRepository;
    private final MedicineRepository medicineRepository;
    private final MedicineService medicineService;
    private final ActivityService activityService;

    public PurchaseService(
            RefillRepository refillRepository,
            MedicineRepository medicineRepository,
            MedicineService medicineService,
            ActivityService activityService) {
        this.refillRepository = refillRepository;
        this.medicineRepository = medicineRepository;
        this.medicineService = medicineService;
        this.activityService = activityService;
    }

    public Map<String, Object> listPurchases(
            String userId,
            String medicineId,
            String supplier,
            String fromDateStr,
            String toDateStr) {
        List<RefillRecord> all = refillRepository.findAllByUserId(userId);
        List<Map<String, Object>> items = new ArrayList<>();

        String medFilter = medicineId == null ? "" : medicineId.trim();
        String supLower = supplier == null ? "" : supplier.trim().toLowerCase();
        LocalDate fromDate = DateUtil.parseDate(fromDateStr);
        LocalDate toDate = DateUtil.parseDate(toDateStr);

        int totalQuantityPurchased = 0;
        double totalSpend = 0.0;
        Set<String> suppliers = new HashSet<>();

        // Newest-first iteration
        for (int i = all.size() - 1; i >= 0; i--) {
            RefillRecord r = all.get(i);
            if (!medFilter.isEmpty() && !r.getMedicineId().equals(medFilter)) continue;
            if (!supLower.isEmpty() && !r.getSupplier().toLowerCase().contains(supLower)) continue;

            String effectiveDateStr = !r.getPurchaseDate().isEmpty() ? r.getPurchaseDate() : r.getRefillDate();
            LocalDate effDate = DateUtil.parseDate(effectiveDateStr);
            if (effDate != null) {
                if (fromDate != null && effDate.isBefore(fromDate)) continue;
                if (toDate != null && effDate.isAfter(toDate)) continue;
            }

            Medicine med = medicineRepository.findById(r.getMedicineId());
            String medName = (med != null && med.getUserId().equals(userId)) ? med.getName() : "Removed Medicine";
            String category = (med != null && med.getUserId().equals(userId)) ? med.getCategory() : "";

            Map<String, Object> dto = r.toMap();
            dto.put("medicineName", medName);
            dto.put("category", category);
            items.add(dto);

            if (r.getAddedUnits() > 0) {
                totalQuantityPurchased += r.getAddedUnits();
            }
            if (!r.getPrice().isBlank()) {
                try {
                    totalSpend += Double.parseDouble(r.getPrice().trim());
                } catch (NumberFormatException ignored) {}
            }
            if (!r.getSupplier().isBlank()) {
                suppliers.add(r.getSupplier().trim().toLowerCase());
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRecords", items.size());
        summary.put("totalQuantityPurchased", totalQuantityPurchased);
        summary.put("totalSpend", Math.round(totalSpend * 100.0) / 100.0);
        summary.put("uniqueSuppliers", suppliers.size());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("purchases", items);
        return result;
    }

    public Map<String, Object> recordPurchase(
            String userId,
            String medicineId,
            Integer quantityPurchased,
            String purchaseDateStr,
            String refillDateStr,
            String priceStr,
            String supplier,
            String notes,
            boolean updateStock) {
        if (ValidationUtil.isBlank(medicineId)) {
            throw new IllegalArgumentException("Medicine is required.");
        }
        if (quantityPurchased == null || quantityPurchased <= 0) {
            throw new IllegalArgumentException("Quantity purchased must be greater than 0.");
        }

        Medicine med = medicineService.requireOwnedMedicine(userId, medicineId);
        if (med.isArchived()) {
            throw new IllegalArgumentException("Cannot record purchase for an archived medicine. Restore it first.");
        }

        LocalDate purchaseDate = DateUtil.parseDate(purchaseDateStr);
        if (purchaseDate == null) purchaseDate = LocalDate.now();
        LocalDate refillDate = DateUtil.parseDate(refillDateStr);
        if (refillDate == null) refillDate = purchaseDate;

        String cleanPrice = "";
        if (!ValidationUtil.isBlank(priceStr)) {
            try {
                double p = Double.parseDouble(priceStr.trim());
                if (p < 0) throw new IllegalArgumentException("Price cannot be negative.");
                cleanPrice = String.format("%.2f", p);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Price must be a valid number.");
            }
        }

        int prevQty = med.getQuantity();
        int newQty = updateStock ? prevQty + quantityPurchased : prevQty;

        if (updateStock) {
            med.setQuantity(newQty);
            med.setLastRefillDate(refillDate);
            medicineRepository.save(med);
            medicineService.refreshPriorityQueue(userId);
        }

        RefillRecord record = new RefillRecord(
                UUID.randomUUID().toString(),
                userId,
                med.getId(),
                prevQty,
                newQty,
                quantityPurchased,
                DateUtil.formatDate(refillDate),
                ValidationUtil.safeTrim(notes).isEmpty() ? "Purchase recorded" : notes.trim(),
                DateUtil.formatDate(purchaseDate),
                cleanPrice,
                ValidationUtil.safeTrim(supplier),
                "PURCHASE"
        );
        refillRepository.add(record);

        activityService.log(
                userId,
                "MEDICINE_REFILLED",
                med.getId(),
                med.getName(),
                "Purchased " + quantityPurchased + " unit(s) of " + med.getName()
                        + (ValidationUtil.isBlank(supplier) ? "" : " from " + supplier.trim()),
                String.valueOf(prevQty),
                String.valueOf(newQty)
        );

        Map<String, Object> dto = record.toMap();
        dto.put("medicineName", med.getName());
        dto.put("category", med.getCategory());
        return dto;
    }
}
