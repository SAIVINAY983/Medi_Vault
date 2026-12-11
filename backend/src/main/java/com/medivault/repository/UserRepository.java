package com.medivault.repository;

import com.medivault.model.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CSV persistence for User accounts.
 */
public class UserRepository {
    private static final String FILE_NAME = "users.csv";
    private static final List<String> HEADERS = List.of("id", "fullName", "householdName", "email", "passwordHash", "createdAt");

    private final CsvStore store;
    private final Map<String, User> usersById = new HashMap<>();
    private final Map<String, User> usersByEmail = new HashMap<>();

    public UserRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        usersById.clear();
        usersByEmail.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 6) continue;
            User u = new User(row.get(0), row.get(1), row.get(2), row.get(3).toLowerCase(), row.get(4), row.get(5));
            usersById.put(u.getId(), u);
            usersByEmail.put(u.getEmail(), u);
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (User u : usersById.values()) {
            rows.add(List.of(u.getId(), u.getFullName(), u.getHouseholdName(), u.getEmail(), u.getPasswordHash(), u.getCreatedAt()));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized User findByEmail(String email) {
        if (email == null) return null;
        return usersByEmail.get(email.trim().toLowerCase());
    }

    public synchronized User findById(String id) {
        return usersById.get(id);
    }

    public synchronized void save(User user) {
        usersById.put(user.getId(), user);
        usersByEmail.put(user.getEmail().toLowerCase(), user);
        persist();
    }
}
