package com.medivault.model;

import java.time.Instant;

/**
 * Authenticated user session.
 */
public class Session {
    private final String token;
    private final String userId;
    private final Instant expiresAt;

    public Session(String token, String userId, Instant expiresAt) {
        this.token = token;
        this.userId = userId;
        this.expiresAt = expiresAt;
    }

    public String getToken() { return token; }
    public String getUserId() { return userId; }
    public Instant getExpiresAt() { return expiresAt; }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
