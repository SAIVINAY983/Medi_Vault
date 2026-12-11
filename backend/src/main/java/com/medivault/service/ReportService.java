package com.medivault.service;

import com.medivault.model.Medicine;
import com.medivault.util.CsvUtil;
import com.medivault.util.DateUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Generates inventory, expired, upcoming expiry, low-stock, family-wise, and purchase reports with safe CSV export.
 */
public class ReportService {
    private static final List<String> EXPORT_HEADERS = List.of(
            "Medicine Name", "Category", "Family Member", "Batch Number",
            "Available Quantity", "Min Stock Threshold", "Low Stock",
            "Expiry Date", "Expiry Status", "Purchase Date", "Last Refill Date", "Notes"
    );

    private final MedicineService medicineService;
    private final PurchaseService purchaseService;

    public ReportService(MedicineService medicineService, PurchaseService purchaseService) {
        this.medicineService = medicineService;
        this.purchaseService = purchaseService;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getReport(String userId, String type) {
        String normalized = type == null ? "inventory" : type.trim().toLowerCase();
        if ("purchases".equals(normalized)) {
            Map<String, Object> res = purchaseService.listPurchases(userId, null, null, null, null);
            return (List<Map<String, Object>>) res.get("purchases");
        }

        List<Medicine> ordered = medicineService.getMedicinesPrioritizedByExpiry(userId);
        List<Map<String, Object>> rows = new ArrayList<>();

        for (Medicine m : ordered) {
            String status = DateUtil.classifyExpiryStatus(m.getExpiryDate());
            boolean include = switch (normalized) {
                case "expired" -> "EXPIRED".equals(status);
                case "upcoming" -> "EXPIRING_7".equals(status) || "EXPIRING_30".equals(status);
                case "low-stock" -> m.isLowStock();
                default -> true;
            };
            if (include) {
                rows.add(m.toMap(medicineService.resolveFamilyName(userId, m.getFamilyMemberId())));
            }
        }
        if ("family".equals(normalized)) {
            rows.sort(Comparator.comparing(r -> String.valueOf(r.get("familyMemberName")), String.CASE_INSENSITIVE_ORDER));
        }
        return rows;
    }

    public String exportCsv(String userId, String type) {
        List<Map<String, Object>> items = getReport(userId, type);
        StringBuilder sb = new StringBuilder();
        sb.append(CsvUtil.formatRow(EXPORT_HEADERS)).append("\r\n");

        for (Map<String, Object> item : items) {
            List<String> row = List.of(
                    CsvUtil.sanitizeForExport(str(item.get("name"))),
                    CsvUtil.sanitizeForExport(str(item.get("category"))),
                    CsvUtil.sanitizeForExport(str(item.get("familyMemberName"))),
                    CsvUtil.sanitizeForExport(str(item.get("batchNumber"))),
                    str(item.get("quantity")),
                    str(item.get("minThreshold")),
                    Boolean.TRUE.equals(item.get("lowStock")) ? "Yes" : "No",
                    str(item.get("expiryDate")),
                    str(item.get("expiryStatus")),
                    str(item.get("purchaseDate")),
                    str(item.get("lastRefillDate")),
                    CsvUtil.sanitizeForExport(str(item.get("notes")))
            );
            sb.append(CsvUtil.formatRow(row)).append("\r\n");
        }
        return sb.toString();
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
