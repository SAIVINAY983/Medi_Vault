package com.medivault.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Replenishment / stock update history entry for a medicine.
 */
public class RefillRecord {
    private final String id;
    private final String userId;
    private final String medicineId;
    private final int previousQuantity;
    private final int newQuantity;
    private final int addedUnits;
    private final String refillDate;
    private final String notes;
    private final String purchaseDate;
    private final String price;
    private final String supplier;
    private final String recordType;

    public RefillRecord(
            String id,
            String userId,
            String medicineId,
            int previousQuantity,
            int newQuantity,
            int addedUnits,
            String refillDate,
            String notes) {
        this(id, userId, medicineId, previousQuantity, newQuantity, addedUnits,
                refillDate, notes, refillDate, "", "", addedUnits > 0 ? "REFILL" : "ADJUSTMENT");
    }

    public RefillRecord(
            String id,
            String userId,
            String medicineId,
            int previousQuantity,
            int newQuantity,
            int addedUnits,
            String refillDate,
            String notes,
            String purchaseDate,
            String price,
            String supplier,
            String recordType) {
        this.id = id;
        this.userId = userId;
        this.medicineId = medicineId;
        this.previousQuantity = previousQuantity;
        this.newQuantity = newQuantity;
        this.addedUnits = addedUnits;
        this.refillDate = refillDate == null ? "" : refillDate;
        this.notes = notes == null ? "" : notes;
        this.purchaseDate = purchaseDate == null ? "" : purchaseDate;
        this.price = price == null ? "" : price;
        this.supplier = supplier == null ? "" : supplier;
        this.recordType = (recordType == null || recordType.isBlank()) ? "REFILL" : recordType;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getMedicineId() { return medicineId; }
    public int getPreviousQuantity() { return previousQuantity; }
    public int getNewQuantity() { return newQuantity; }
    public int getAddedUnits() { return addedUnits; }
    public String getRefillDate() { return refillDate; }
    public String getNotes() { return notes; }
    public String getPurchaseDate() { return purchaseDate; }
    public String getPrice() { return price; }
    public String getSupplier() { return supplier; }
    public String getRecordType() { return recordType; }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("medicineId", medicineId);
        map.put("previousQuantity", previousQuantity);
        map.put("newQuantity", newQuantity);
        map.put("addedUnits", addedUnits);
        map.put("refillDate", refillDate);
        map.put("notes", notes);
        map.put("purchaseDate", purchaseDate);
        map.put("price", price);
        map.put("supplier", supplier);
        map.put("recordType", recordType);
        return map;
    }
}
