package com.medivault.repository;

import com.medivault.model.ActivityRecord;

import java.util.ArrayList;
import java.util.List;

/**
 * CSV persistence for Medicine Activity History records.
 */
public class ActivityRepository {
    private static final String FILE_NAME = "activities.csv";
    private static final List<String> HEADERS = List.of(
            "id", "userId", "activityType", "medicineId", "medicineName",
            "description", "timestamp", "previousValue", "newValue"
    );

    private final CsvStore store;
    private final List<ActivityRecord> records = new ArrayList<>();

    public ActivityRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        records.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 9) continue;
            records.add(new ActivityRecord(
                    row.get(0),
                    row.get(1),
                    row.get(2),
                    row.get(3),
                    row.get(4),
                    row.get(5),
                    row.get(6),
                    row.get(7),
                    row.get(8)
            ));
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (ActivityRecord r : records) {
            rows.add(List.of(
                    r.getId(),
                    r.getUserId(),
                    r.getActivityType(),
                    r.getMedicineId(),
                    r.getMedicineName(),
                    r.getDescription(),
                    r.getTimestamp(),
                    r.getPreviousValue(),
                    r.getNewValue()
            ));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized void add(ActivityRecord record) {
        records.add(record);
        persist();
    }

    /**
     * Returns all activity records for a user, sorted newest-first.
     */
    public synchronized List<ActivityRecord> findAllByUserId(String userId) {
        List<ActivityRecord> result = new ArrayList<>();
        for (int i = records.size() - 1; i >= 0; i--) {
            ActivityRecord r = records.get(i);
            if (r.getUserId().equals(userId)) {
                result.add(r);
            }
        }
        return result;
    }
}
