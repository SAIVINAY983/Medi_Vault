package com.medivault.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Family member profile belonging to a user's household.
 */
public class FamilyMember {
    private final String id;
    private final String userId;
    private String name;
    private String relationship;
    private String notes;

    public FamilyMember(String id, String userId, String name, String relationship, String notes) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.relationship = relationship;
        this.notes = notes == null ? "" : notes;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRelationship() { return relationship; }
    public void setRelationship(String relationship) { this.relationship = relationship; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }

    public Map<String, Object> toMap(int medicineCount) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("relationship", relationship);
        map.put("notes", notes);
        map.put("medicineCount", medicineCount);
        return map;
    }
}
