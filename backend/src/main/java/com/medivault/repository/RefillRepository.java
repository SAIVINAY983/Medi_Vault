package com.medivault.repository;

import com.medivault.model.RefillRecord;

import java.util.ArrayList;
import java.util.List;

/**
 * CSV persistence for Medicine replenishment history.
 */
public class RefillRepository {
    private static final String FILE_NAME = "refills.csv";
    private static final List<String> HEADERS = List.of(
            "id", "userId", "medicineId", "previousQuantity", "newQuantity", "addedUnits",
            "refillDate", "notes", "purchaseDate", "price", "supplier", "recordType"
    );

    private final CsvStore store;
    private final List<RefillRecord> records = new ArrayList<>();

    public RefillRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        records.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 8) continue;
            String purchaseDate = row.size() >= 9 ? row.get(8) : row.get(6);
            String price = row.size() >= 10 ? row.get(9) : "";
            String supplier = row.size() >= 11 ? row.get(10) : "";
            String recordType = row.size() >= 12 ? row.get(11) : "REFILL";
            RefillRecord r = new RefillRecord(
                    row.get(0),
                    row.get(1),
                    row.get(2),
                    parseIntSafe(row.get(3)),
                    parseIntSafe(row.get(4)),
                    parseIntSafe(row.get(5)),
                    row.get(6),
                    row.get(7),
                    purchaseDate,
                    price,
                    supplier,
                    recordType
            );
            records.add(r);
        }
    }

    private int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (RefillRecord r : records) {
            rows.add(List.of(
                    r.getId(),
                    r.getUserId(),
                    r.getMedicineId(),
                    String.valueOf(r.getPreviousQuantity()),
                    String.valueOf(r.getNewQuantity()),
                    String.valueOf(r.getAddedUnits()),
                    r.getRefillDate(),
                    r.getNotes(),
                    r.getPurchaseDate(),
                    r.getPrice(),
                    r.getSupplier(),
                    r.getRecordType()
            ));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized void add(RefillRecord record) {
        records.add(record);
        persist();
    }

    public synchronized List<RefillRecord> findByMedicine(String userId, String medicineId) {
        List<RefillRecord> result = new ArrayList<>();
        for (int i = records.size() - 1; i >= 0; i--) {
            RefillRecord r = records.get(i);
            if (r.getUserId().equals(userId) && r.getMedicineId().equals(medicineId)) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized List<RefillRecord> findAllByUserId(String userId) {
        List<RefillRecord> result = new ArrayList<>();
        for (RefillRecord r : records) {
            if (r.getUserId().equals(userId)) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized void deleteByMedicine(String userId, String medicineId) {
        boolean removed = records.removeIf(r -> r.getUserId().equals(userId) && r.getMedicineId().equals(medicineId));
        if (removed) {
            persist();
        }
    }
}
