package com.medivault.service;

import com.medivault.model.FamilyMember;
import com.medivault.model.Medicine;
import com.medivault.repository.FamilyRepository;
import com.medivault.repository.MedicineRepository;
import com.medivault.util.ValidationUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Business logic for managing household family members.
 */
public class FamilyService {
    private final FamilyRepository familyRepository;
    private final MedicineRepository medicineRepository;
    private final ActivityService activityService;

    public FamilyService(FamilyRepository familyRepository, MedicineRepository medicineRepository, ActivityService activityService) {
        this.familyRepository = familyRepository;
        this.medicineRepository = medicineRepository;
        this.activityService = activityService;
    }

    public List<Map<String, Object>> listFamilyMembers(String userId) {
        List<FamilyMember> members = familyRepository.findAllByUserId(userId);
        members.sort(Comparator.comparing(FamilyMember::getName, String.CASE_INSENSITIVE_ORDER));

        Map<String, Integer> counts = new HashMap<>();
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            if (!m.getFamilyMemberId().isEmpty()) {
                counts.merge(m.getFamilyMemberId(), 1, Integer::sum);
            }
        }

        List<Map<String, Object>> result = new ArrayList<>(members.size());
        for (FamilyMember fm : members) {
            result.add(fm.toMap(counts.getOrDefault(fm.getId(), 0)));
        }
        return result;
    }

    public Map<String, Object> createFamilyMember(String userId, String name, String relationship, String notes) {
        if (ValidationUtil.isBlank(name)) {
            throw new IllegalArgumentException("Family member name is required.");
        }
        if (ValidationUtil.isBlank(relationship)) {
            throw new IllegalArgumentException("Relationship is required.");
        }
        FamilyMember fm = new FamilyMember(
                UUID.randomUUID().toString(),
                userId,
                name.trim(),
                relationship.trim(),
                ValidationUtil.safeTrim(notes)
        );
        familyRepository.save(fm);
        activityService.log(userId, "FAMILY_ADDED", "", "",
                "Added family member: " + fm.getName() + " (" + fm.getRelationship() + ")", "", fm.getName());
        return fm.toMap(0);
    }

    public Map<String, Object> updateFamilyMember(String userId, String id, String name, String relationship, String notes) {
        FamilyMember existing = familyRepository.findById(id);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new SecurityException("Family member not found.");
        }
        if (ValidationUtil.isBlank(name)) {
            throw new IllegalArgumentException("Family member name is required.");
        }
        if (ValidationUtil.isBlank(relationship)) {
            throw new IllegalArgumentException("Relationship is required.");
        }
        existing.setName(name.trim());
        existing.setRelationship(relationship.trim());
        if (notes != null) existing.setNotes(notes.trim());
        familyRepository.save(existing);

        int count = countMedicines(userId, id);
        return existing.toMap(count);
    }

    public void deleteFamilyMember(String userId, String id) {
        FamilyMember existing = familyRepository.findById(id);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new SecurityException("Family member not found.");
        }
        int assigned = countMedicines(userId, id);
        if (assigned > 0) {
            throw new IllegalStateException("Cannot delete family member while " + assigned + " medicine(s) are assigned to them. Reassign or remove those medicines first.");
        }
        familyRepository.delete(id);
        activityService.log(userId, "FAMILY_DELETED", "", "",
                "Deleted family member: " + existing.getName(), existing.getName(), "");
    }

    private int countMedicines(String userId, String familyMemberId) {
        int count = 0;
        for (Medicine m : medicineRepository.findAllByUserId(userId)) {
            if (familyMemberId.equals(m.getFamilyMemberId())) {
                count++;
            }
        }
        return count;
    }
}
