package com.medivault.service;

import com.medivault.model.Session;
import com.medivault.model.User;
import com.medivault.repository.UserRepository;
import com.medivault.util.HttpUtil;
import com.medivault.util.PasswordUtil;
import com.medivault.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles user registration, login, logout, and session-token validation.
 */
public class AuthService {
    private static final long SESSION_HOURS = 24 * 7; // 7 days
    private final UserRepository userRepository;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public AuthResult register(String fullName, String householdName, String email, String password) {
        if (ValidationUtil.isBlank(fullName)) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw new IllegalStateException("An account with this email already exists.");
        }

        String id = UUID.randomUUID().toString();
        String household = ValidationUtil.isBlank(householdName) ? fullName.trim() + "'s Household" : householdName.trim();
        String hash = PasswordUtil.hashPassword(password);
        User user = new User(id, fullName.trim(), household, normalizedEmail, hash, Instant.now().toString());
        userRepository.save(user);

        String token = createSession(user.getId());
        return new AuthResult(token, user);
    }

    public AuthResult login(String email, String password) {
        if (!ValidationUtil.isValidEmail(email) || ValidationUtil.isBlank(password)) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        User user = userRepository.findByEmail(email);
        if (user == null || !PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
            throw new SecurityException("Invalid email or password.");
        }
        String token = createSession(user.getId());
        return new AuthResult(token, user);
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public User authenticate(HttpExchange exchange) {
        String token = HttpUtil.extractBearerToken(exchange);
        if (token == null || token.isEmpty()) {
            return null;
        }
        Session session = sessions.get(token);
        if (session == null || session.isExpired()) {
            if (session != null) sessions.remove(token);
            return null;
        }
        return userRepository.findById(session.getUserId());
    }

    private String createSession(String userId) {
        String token = PasswordUtil.generateToken();
        sessions.put(token, new Session(token, userId, Instant.now().plus(SESSION_HOURS, ChronoUnit.HOURS)));
        return token;
    }

    public record AuthResult(String token, User user) {}
}
