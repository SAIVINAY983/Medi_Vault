package com.medivault.repository;

import com.medivault.model.Medicine;
import com.medivault.util.DateUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CSV persistence and HashMap indexing for Medicine records.
 */
public class MedicineRepository {
    private static final String FILE_NAME = "medicines.csv";
    private static final List<String> HEADERS = List.of(
            "id", "userId", "name", "category", "familyMemberId", "batchNumber",
            "quantity", "minThreshold", "expiryDate", "purchaseDate", "notes", "lastRefillDate", "createdAt",
            "archived", "archivedAt"
    );

    private final CsvStore store;
    private final Map<String, Medicine> medicinesById = new HashMap<>();

    public MedicineRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        medicinesById.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 13) continue;
            LocalDate expiry = DateUtil.parseDate(row.get(8));
            if (expiry == null) continue;
            int qty = parseIntSafe(row.get(6), 0);
            int min = parseIntSafe(row.get(7), 0);
            boolean archived = row.size() >= 14 && "true".equalsIgnoreCase(row.get(13).trim());
            String archivedAt = row.size() >= 15 ? row.get(14) : "";
            Medicine m = new Medicine(
                    row.get(0),
                    row.get(1),
                    row.get(2),
                    row.get(3),
                    row.get(4),
                    row.get(5),
                    qty,
                    min,
                    expiry,
                    DateUtil.parseDate(row.get(9)),
                    row.get(10),
                    DateUtil.parseDate(row.get(11)),
                    row.get(12),
                    archived,
                    archivedAt
            );
            medicinesById.put(m.getId(), m);
        }
    }

    private int parseIntSafe(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (Medicine m : medicinesById.values()) {
            rows.add(List.of(
                    m.getId(),
                    m.getUserId(),
                    m.getName(),
                    m.getCategory(),
                    m.getFamilyMemberId(),
                    m.getBatchNumber(),
                    String.valueOf(m.getQuantity()),
                    String.valueOf(m.getMinThreshold()),
                    DateUtil.formatDate(m.getExpiryDate()),
                    DateUtil.formatDate(m.getPurchaseDate()),
                    m.getNotes(),
                    DateUtil.formatDate(m.getLastRefillDate()),
                    m.getCreatedAt(),
                    String.valueOf(m.isArchived()),
                    m.getArchivedAt()
            ));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized Medicine findById(String id) {
        return medicinesById.get(id);
    }

    /**
     * Returns active (non-archived) medicines for a user.
     */
    public synchronized List<Medicine> findAllByUserId(String userId) {
        List<Medicine> list = new ArrayList<>();
        for (Medicine m : medicinesById.values()) {
            if (m.getUserId().equals(userId) && !m.isArchived()) {
                list.add(m);
            }
        }
        return list;
    }

    public synchronized List<Medicine> findArchivedByUserId(String userId) {
        List<Medicine> list = new ArrayList<>();
        for (Medicine m : medicinesById.values()) {
            if (m.getUserId().equals(userId) && m.isArchived()) {
                list.add(m);
            }
        }
        return list;
    }

    public synchronized void save(Medicine medicine) {
        medicinesById.put(medicine.getId(), medicine);
        persist();
    }

    public synchronized void delete(String id) {
        medicinesById.remove(id);
        persist();
    }
}
