package com.medivault.model;

import com.medivault.util.DateUtil;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Household medicine inventory record.
 */
public class Medicine {
    private final String id;
    private final String userId;
    private String name;
    private String category;
    private String familyMemberId;
    private String batchNumber;
    private int quantity;
    private int minThreshold;
    private LocalDate expiryDate;
    private LocalDate purchaseDate;
    private String notes;
    private LocalDate lastRefillDate;
    private final String createdAt;
    private boolean archived;
    private String archivedAt;

    public Medicine(
            String id,
            String userId,
            String name,
            String category,
            String familyMemberId,
            String batchNumber,
            int quantity,
            int minThreshold,
            LocalDate expiryDate,
            LocalDate purchaseDate,
            String notes,
            LocalDate lastRefillDate,
            String createdAt) {
        this(id, userId, name, category, familyMemberId, batchNumber, quantity, minThreshold,
                expiryDate, purchaseDate, notes, lastRefillDate, createdAt, false, "");
    }

    public Medicine(
            String id,
            String userId,
            String name,
            String category,
            String familyMemberId,
            String batchNumber,
            int quantity,
            int minThreshold,
            LocalDate expiryDate,
            LocalDate purchaseDate,
            String notes,
            LocalDate lastRefillDate,
            String createdAt,
            boolean archived,
            String archivedAt) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.category = category;
        this.familyMemberId = familyMemberId == null ? "" : familyMemberId;
        this.batchNumber = batchNumber == null ? "" : batchNumber;
        this.quantity = quantity;
        this.minThreshold = minThreshold;
        this.expiryDate = expiryDate;
        this.purchaseDate = purchaseDate;
        this.notes = notes == null ? "" : notes;
        this.lastRefillDate = lastRefillDate;
        this.createdAt = createdAt;
        this.archived = archived;
        this.archivedAt = archivedAt == null ? "" : archivedAt;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getFamilyMemberId() { return familyMemberId; }
    public void setFamilyMemberId(String familyMemberId) { this.familyMemberId = familyMemberId == null ? "" : familyMemberId; }
    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber == null ? "" : batchNumber; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public int getMinThreshold() { return minThreshold; }
    public void setMinThreshold(int minThreshold) { this.minThreshold = minThreshold; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
    public LocalDate getLastRefillDate() { return lastRefillDate; }
    public void setLastRefillDate(LocalDate lastRefillDate) { this.lastRefillDate = lastRefillDate; }
    public String getCreatedAt() { return createdAt; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public String getArchivedAt() { return archivedAt; }
    public void setArchivedAt(String archivedAt) { this.archivedAt = archivedAt == null ? "" : archivedAt; }

    public boolean isLowStock() {
        return quantity <= minThreshold;
    }

    public Map<String, Object> toMap(String familyMemberName) {
        long daysLeft = DateUtil.daysUntilExpiry(expiryDate);
        String expiryStatus = DateUtil.classifyExpiryStatus(expiryDate);

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("category", category);
        map.put("familyMemberId", familyMemberId);
        map.put("familyMemberName", familyMemberName);
        map.put("batchNumber", batchNumber);
        map.put("quantity", quantity);
        map.put("minThreshold", minThreshold);
        map.put("lowStock", isLowStock());
        map.put("expiryDate", DateUtil.formatDate(expiryDate));
        map.put("purchaseDate", DateUtil.formatDate(purchaseDate));
        map.put("lastRefillDate", DateUtil.formatDate(lastRefillDate));
        map.put("daysUntilExpiry", daysLeft);
        map.put("expiryStatus", expiryStatus);
        map.put("notes", notes);
        map.put("createdAt", createdAt);
        map.put("archived", archived);
        map.put("archivedAt", archivedAt);
        return map;
    }
}
