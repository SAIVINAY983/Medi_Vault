package com.medivault.service;

import com.medivault.model.Medicine;
import com.medivault.util.DateUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates expiry alerts (via PriorityQueue), low-stock alerts, and live dashboard summaries.
 */
public class AlertService {
    private final MedicineService medicineService;

    public AlertService(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    public Map<String, Object> getExpiryAlerts(String userId) {
        List<Medicine> ordered = medicineService.getMedicinesPrioritizedByExpiry(userId);
        List<Map<String, Object>> expired = new ArrayList<>();
        List<Map<String, Object>> expiring7 = new ArrayList<>();
        List<Map<String, Object>> expiring30 = new ArrayList<>();
        List<Map<String, Object>> safe = new ArrayList<>();

        for (Medicine m : ordered) {
            Map<String, Object> dto = m.toMap(medicineService.resolveFamilyName(userId, m.getFamilyMemberId()));
            String status = DateUtil.classifyExpiryStatus(m.getExpiryDate());
            switch (status) {
                case "EXPIRED" -> expired.add(dto);
                case "EXPIRING_7" -> expiring7.add(dto);
                case "EXPIRING_30" -> expiring30.add(dto);
                default -> safe.add(dto);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("expired", expired);
        result.put("expiring7Days", expiring7);
        result.put("expiring30Days", expiring30);
        result.put("safe", safe);
        return result;
    }

    public List<Map<String, Object>> getLowStockAlerts(String userId) {
        List<Medicine> ordered = medicineService.getMedicinesPrioritizedByExpiry(userId);
        List<Map<String, Object>> lowStock = new ArrayList<>();
        for (Medicine m : ordered) {
            if (m.isLowStock()) {
                lowStock.add(m.toMap(medicineService.resolveFamilyName(userId, m.getFamilyMemberId())));
            }
        }
        return lowStock;
    }

    public Map<String, Object> getDashboardSummary(String userId) {
        List<Medicine> ordered = medicineService.getMedicinesPrioritizedByExpiry(userId);

        int total = ordered.size();
        int expiredCount = 0;
        int expiring30Count = 0;
        int lowStockCount = 0;

        List<Map<String, Object>> upcomingExpiry = new ArrayList<>();
        List<Map<String, Object>> lowStockAlerts = new ArrayList<>();

        for (Medicine m : ordered) {
            String status = DateUtil.classifyExpiryStatus(m.getExpiryDate());
            Map<String, Object> dto = m.toMap(medicineService.resolveFamilyName(userId, m.getFamilyMemberId()));

            if ("EXPIRED".equals(status)) {
                expiredCount++;
            } else if ("EXPIRING_7".equals(status) || "EXPIRING_30".equals(status)) {
                expiring30Count++;
            }

            if (upcomingExpiry.size() < 5 && ("EXPIRED".equals(status) || "EXPIRING_7".equals(status) || "EXPIRING_30".equals(status))) {
                upcomingExpiry.add(dto);
            }

            if (m.isLowStock()) {
                lowStockCount++;
                if (lowStockAlerts.size() < 5) {
                    lowStockAlerts.add(dto);
                }
            }
        }

        // Recently added (by createdAt descending)
        List<Medicine> byCreated = new ArrayList<>(ordered);
        byCreated.sort(Comparator.comparing(Medicine::getCreatedAt).reversed());
        List<Map<String, Object>> recentlyAdded = new ArrayList<>();
        for (int i = 0; i < Math.min(5, byCreated.size()); i++) {
            Medicine m = byCreated.get(i);
            recentlyAdded.add(m.toMap(medicineService.resolveFamilyName(userId, m.getFamilyMemberId())));
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalMedicines", total);
        summary.put("expiringWithin30Days", expiring30Count);
        summary.put("expiredMedicines", expiredCount);
        summary.put("lowStockMedicines", lowStockCount);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("summary", summary);
        payload.put("upcomingExpiry", upcomingExpiry);
        payload.put("lowStockAlerts", lowStockAlerts);
        payload.put("recentlyAdded", recentlyAdded);
        return payload;
    }
}
