package com.medivault.repository;

import com.medivault.model.FamilyMember;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CSV persistence for FamilyMember records.
 */
public class FamilyRepository {
    private static final String FILE_NAME = "family_members.csv";
    private static final List<String> HEADERS = List.of("id", "userId", "name", "relationship", "notes");

    private final CsvStore store;
    private final Map<String, FamilyMember> membersById = new HashMap<>();

    public FamilyRepository(CsvStore store) {
        this.store = store;
        load();
    }

    private synchronized void load() {
        membersById.clear();
        for (List<String> row : store.readRows(FILE_NAME, HEADERS)) {
            if (row.size() < 5) continue;
            FamilyMember fm = new FamilyMember(row.get(0), row.get(1), row.get(2), row.get(3), row.get(4));
            membersById.put(fm.getId(), fm);
        }
    }

    private synchronized void persist() {
        List<List<String>> rows = new ArrayList<>();
        for (FamilyMember fm : membersById.values()) {
            rows.add(List.of(fm.getId(), fm.getUserId(), fm.getName(), fm.getRelationship(), fm.getNotes()));
        }
        store.writeRows(FILE_NAME, HEADERS, rows);
    }

    public synchronized FamilyMember findById(String id) {
        return membersById.get(id);
    }

    public synchronized List<FamilyMember> findAllByUserId(String userId) {
        List<FamilyMember> list = new ArrayList<>();
        for (FamilyMember fm : membersById.values()) {
            if (fm.getUserId().equals(userId)) {
                list.add(fm);
            }
        }
        return list;
    }

    public synchronized void save(FamilyMember member) {
        membersById.put(member.getId(), member);
        persist();
    }

    public synchronized void delete(String id) {
        membersById.remove(id);
        persist();
    }
}
