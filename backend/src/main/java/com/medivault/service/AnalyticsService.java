package com.medivault.service;

import com.medivault.model.Medicine;
import com.medivault.model.RefillRecord;
import com.medivault.repository.MedicineRepository;
import com.medivault.repository.RefillRepository;
import com.medivault.util.DateUtil;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes real-time inventory analytics for categories, family members, expiry trends, monthly additions, and refills.
 */
public class AnalyticsService {
    private final MedicineRepository medicineRepository;
    private final RefillRepository refillRepository;
    private final MedicineService medicineService;

    public AnalyticsService(
            MedicineRepository medicineRepository,
            RefillRepository refillRepository,
            MedicineService medicineService) {
        this.medicineRepository = medicineRepository;
        this.refillRepository = refillRepository;
        this.medicineService = medicineService;
    }

    public Map<String, Object> getAnalytics(String userId) {
        List<Medicine> active = medicineRepository.findAllByUserId(userId);
        List<RefillRecord> refills = refillRepository.findAllByUserId(userId);

        Map<String, int[]> catStats = new LinkedHashMap<>();
        Map<String, int[]> famStats = new LinkedHashMap<>();
        Map<String, Integer> lowStockByCat = new LinkedHashMap<>();

        int expired = 0;
        int expiring7 = 0;
        int expiring15 = 0;
        int expiring30 = 0;
        int safe = 0;
        int lowStockCount = 0;
        int healthyCount = 0;

        // Last 6 months buckets (YYYY-MM)
        YearMonth nowYm = YearMonth.now();
        Map<String, Integer> monthlyAdditions = new LinkedHashMap<>();
        Map<String, Integer> monthlyRefills = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            String key = nowYm.minusMonths(i).toString();
            monthlyAdditions.put(key, 0);
            monthlyRefills.put(key, 0);
        }

        for (Medicine m : active) {
            // Category stats
            String cat = m.getCategory().isEmpty() ? "Other" : m.getCategory();
            catStats.computeIfAbsent(cat, k -> new int[2]);
            catStats.get(cat)[0]++;
            catStats.get(cat)[1] += m.getQuantity();

            // Family stats
            String famName = medicineService.resolveFamilyName(userId, m.getFamilyMemberId());
            famStats.computeIfAbsent(famName, k -> new int[2]);
            famStats.get(famName)[0]++;
            famStats.get(famName)[1] += m.getQuantity();

            // Expiry breakdown
            long days = DateUtil.daysUntilExpiry(m.getExpiryDate());
            if (days < 0) expired++;
            else if (days <= 7) expiring7++;
            else if (days <= 15) expiring15++;
            else if (days <= 30) expiring30++;
            else safe++;

            // Low-stock breakdown
            if (m.isLowStock()) {
                lowStockCount++;
                lowStockByCat.merge(cat, 1, Integer::sum);
            } else {
                healthyCount++;
            }

            // Monthly additions (using createdAt YYYY-MM)
            if (m.getCreatedAt() != null && m.getCreatedAt().length() >= 7) {
                String ym = m.getCreatedAt().substring(0, 7);
                if (monthlyAdditions.containsKey(ym)) {
                    monthlyAdditions.put(ym, monthlyAdditions.get(ym) + 1);
                }
            }
        }

        for (RefillRecord r : refills) {
            if (r.getAddedUnits() > 0 && r.getRefillDate() != null && r.getRefillDate().length() >= 7) {
                String ym = r.getRefillDate().substring(0, 7);
                if (monthlyRefills.containsKey(ym)) {
                    monthlyRefills.put(ym, monthlyRefills.get(ym) + 1);
                }
            }
        }

        Map<String, Object> expiryBreakdown = new LinkedHashMap<>();
        expiryBreakdown.put("expired", expired);
        expiryBreakdown.put("expiring7Days", expiring7);
        expiryBreakdown.put("expiring15Days", expiring15);
        expiryBreakdown.put("expiring30Days", expiring30);
        expiryBreakdown.put("safe", safe);

        Map<String, Object> lowStockSummary = new LinkedHashMap<>();
        lowStockSummary.put("lowStockCount", lowStockCount);
        lowStockSummary.put("healthyCount", healthyCount);
        lowStockSummary.put("byCategory", mapToCountList(lowStockByCat, "category"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalActiveMedicines", active.size());
        result.put("byCategory", statsMapToList(catStats, "category"));
        result.put("byFamilyMember", statsMapToList(famStats, "familyMemberName"));
        result.put("expiryBreakdown", expiryBreakdown);
        result.put("lowStockSummary", lowStockSummary);
        result.put("monthlyAdditions", mapToCountList(monthlyAdditions, "month"));
        result.put("monthlyRefills", mapToCountList(monthlyRefills, "month"));
        return result;
    }

    private List<Map<String, Object>> statsMapToList(Map<String, int[]> stats, String labelKey) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, int[]> e : stats.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put(labelKey, e.getKey());
            m.put("count", e.getValue()[0]);
            m.put("totalQuantity", e.getValue()[1]);
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> mapToCountList(Map<String, Integer> map, String labelKey) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put(labelKey, e.getKey());
            m.put("count", e.getValue());
            list.add(m);
        }
        return list;
    }
}
