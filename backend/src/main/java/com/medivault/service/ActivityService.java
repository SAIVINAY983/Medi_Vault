package com.medivault.service;

import com.medivault.model.ActivityRecord;
import com.medivault.repository.ActivityRepository;
import com.medivault.util.DateUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Logs and queries user-isolated inventory activity history.
 */
public class ActivityService {
    private final ActivityRepository activityRepository;

    public ActivityService(ActivityRepository activityRepository) {
        this.activityRepository = activityRepository;
    }

    public void log(
            String userId,
            String activityType,
            String medicineId,
            String medicineName,
            String description,
            String previousValue,
            String newValue) {
        ActivityRecord record = new ActivityRecord(
                UUID.randomUUID().toString(),
                userId,
                activityType,
                medicineId,
                medicineName,
                description,
                Instant.now().toString(),
                previousValue,
                newValue
        );
        activityRepository.add(record);
    }

    public List<Map<String, Object>> listActivities(
            String userId,
            String search,
            String activityType,
            String fromDateStr,
            String toDateStr) {
        List<ActivityRecord> all = activityRepository.findAllByUserId(userId);
        List<Map<String, Object>> filtered = new ArrayList<>();

        String searchLower = search == null ? "" : search.trim().toLowerCase();
        String typeFilter = activityType == null ? "" : activityType.trim();
        LocalDate fromDate = DateUtil.parseDate(fromDateStr);
        LocalDate toDate = DateUtil.parseDate(toDateStr);

        for (ActivityRecord r : all) {
            if (!typeFilter.isEmpty() && !r.getActivityType().equalsIgnoreCase(typeFilter)) {
                continue;
            }
            if (!searchLower.isEmpty()) {
                boolean matchName = r.getMedicineName().toLowerCase().contains(searchLower);
                boolean matchDesc = r.getDescription().toLowerCase().contains(searchLower);
                if (!matchName && !matchDesc) continue;
            }
            if (fromDate != null || toDate != null) {
                String datePart = r.getTimestamp().length() >= 10 ? r.getTimestamp().substring(0, 10) : "";
                LocalDate recordDate = DateUtil.parseDate(datePart);
                if (recordDate != null) {
                    if (fromDate != null && recordDate.isBefore(fromDate)) continue;
                    if (toDate != null && recordDate.isAfter(toDate)) continue;
                }
            }
            filtered.add(r.toMap());
        }
        return filtered;
    }
}
