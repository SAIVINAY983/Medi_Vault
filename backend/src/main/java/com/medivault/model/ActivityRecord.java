package com.medivault.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Audit trail entry for household medicine and family inventory changes.
 */
public class ActivityRecord {
    private final String id;
    private final String userId;
    private final String activityType;
    private final String medicineId;
    private final String medicineName;
    private final String description;
    private final String timestamp;
    private final String previousValue;
    private final String newValue;

    public ActivityRecord(
            String id,
            String userId,
            String activityType,
            String medicineId,
            String medicineName,
            String description,
            String timestamp,
            String previousValue,
            String newValue) {
        this.id = id;
        this.userId = userId;
        this.activityType = activityType;
        this.medicineId = medicineId == null ? "" : medicineId;
        this.medicineName = medicineName == null ? "" : medicineName;
        this.description = description == null ? "" : description;
        this.timestamp = timestamp;
        this.previousValue = previousValue == null ? "" : previousValue;
        this.newValue = newValue == null ? "" : newValue;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getActivityType() { return activityType; }
    public String getMedicineId() { return medicineId; }
    public String getMedicineName() { return medicineName; }
    public String getDescription() { return description; }
    public String getTimestamp() { return timestamp; }
    public String getPreviousValue() { return previousValue; }
    public String getNewValue() { return newValue; }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("activityType", activityType);
        map.put("medicineId", medicineId);
        map.put("medicineName", medicineName);
        map.put("description", description);
        map.put("timestamp", timestamp);
        map.put("previousValue", previousValue);
        map.put("newValue", newValue);
        return map;
    }
}
