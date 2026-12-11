package com.medivault.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Household account owner.
 */
public class User {
    private final String id;
    private String fullName;
    private String householdName;
    private final String email;
    private String passwordHash;
    private final String createdAt;

    public User(String id, String fullName, String householdName, String email, String passwordHash, String createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.householdName = householdName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getHouseholdName() { return householdName; }
    public void setHouseholdName(String householdName) { this.householdName = householdName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getCreatedAt() { return createdAt; }

    /**
     * Safe public representation (never includes passwordHash).
     */
    public Map<String, Object> toPublicMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("fullName", fullName);
        map.put("householdName", householdName);
        map.put("email", email);
        map.put("createdAt", createdAt);
        return map;
    }
}
