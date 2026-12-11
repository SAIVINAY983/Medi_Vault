package com.medivault;

import com.medivault.repository.CsvStore;
import com.medivault.server.HttpServerConfig;
import com.medivault.util.JsonUtil;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * End-to-end Core Java integration and unit test runner for MediVault.
 */
public class MediVaultTests {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static String baseUrl;
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        Path tempDir = Files.createTempDirectory("medivault-test-");
        CsvStore store = new CsvStore(tempDir);
        HttpServerConfig server = new HttpServerConfig(0, store);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getPort();

        try {
            testHealthEndpoint();
            String tokenA = testAuthFlow();
            String tokenB = registerUser("User B", "userb@example.com", "secret123");
            testUnauthenticatedProtection();
            String familyId = testFamilyManagement(tokenA);
            testMedicinePriorityQueueAndRefill(tokenA, tokenB, familyId);
            testDuplicateDetection(tokenA, tokenB);
            testActivityHistory(tokenA, tokenB);
            testBulkCsvImport(tokenA);
            testBackupAndRestore(tokenA);
            testPurchaseHistory(tokenA, tokenB);
            testCustomAlertSettings(tokenA, tokenB);
            testAnalytics(tokenA);
            testArchiveRestoreAndPermanentDelete(tokenA);
            testPrintableReports(tokenA);
            testReportsAndCsvInjectionProtection(tokenA);
            server.stop(0);

            // Verify CSV persistence across server restart
            HttpServerConfig restarted = new HttpServerConfig(0, new CsvStore(tempDir));
            restarted.start();
            baseUrl = "http://127.0.0.1:" + restarted.getPort();
            testCsvPersistenceAfterRestart();
            restarted.stop(0);

            System.out.println("\nALL TESTS PASSED (" + passed + " assertions)");
        } finally {
            deleteDirectory(tempDir);
        }
    }

    private static void testHealthEndpoint() throws Exception {
        HttpResponse<String> res = request("GET", "/api/health", null, null);
        assertEq(200, res.statusCode(), "Health endpoint should return 200");
        Map<String, Object> body = JsonUtil.parseObject(res.body());
        assertEq("ok", body.get("status"), "Health status should be ok");
    }

    private static String testAuthFlow() throws Exception {
        // Register
        String token = registerUser("Aarav Sharma", "aarav@example.com", "pass1234");
        assertTrue(token != null && !token.isEmpty(), "Token should be returned on register");

        // Duplicate email should return 409
        HttpResponse<String> dup = request("POST", "/api/auth/register", null,
                "{\"fullName\":\"Dup\",\"email\":\"aarav@example.com\",\"password\":\"pass1234\"}");
        assertEq(409, dup.statusCode(), "Duplicate email should return 409");

        // Login with wrong password -> 401
        HttpResponse<String> badLogin = request("POST", "/api/auth/login", null,
                "{\"email\":\"aarav@example.com\",\"password\":\"wrongpass\"}");
        assertEq(401, badLogin.statusCode(), "Wrong password should return 401");

        // Logout & verify token invalidated
        HttpResponse<String> logoutRes = request("POST", "/api/auth/logout", token, "{}");
        assertEq(200, logoutRes.statusCode(), "Logout should return 200");
        HttpResponse<String> meAfterLogout = request("GET", "/api/auth/me", token, null);
        assertEq(401, meAfterLogout.statusCode(), "Token after logout should be 401");

        // Login again
        HttpResponse<String> loginRes = request("POST", "/api/auth/login", null,
                "{\"email\":\"aarav@example.com\",\"password\":\"pass1234\"}");
        assertEq(200, loginRes.statusCode(), "Login should succeed");
        Map<String, Object> loginBody = JsonUtil.parseObject(loginRes.body());
        return String.valueOf(loginBody.get("token"));
    }

    private static String registerUser(String name, String email, String password) throws Exception {
        String json = String.format("{\"fullName\":\"%s\",\"householdName\":\"Test House\",\"email\":\"%s\",\"password\":\"%s\"}",
                name, email, password);
        HttpResponse<String> res = request("POST", "/api/auth/register", null, json);
        assertEq(201, res.statusCode(), "Register should return 201 for " + email);
        Map<String, Object> body = JsonUtil.parseObject(res.body());
        return String.valueOf(body.get("token"));
    }

    private static void testUnauthenticatedProtection() throws Exception {
        HttpResponse<String> res = request("GET", "/api/medicines", null, null);
        assertEq(401, res.statusCode(), "Protected /api/medicines without token should return 401");
    }

    private static String testFamilyManagement(String token) throws Exception {
        HttpResponse<String> createRes = request("POST", "/api/family", token,
                "{\"name\":\"Priya Sharma\",\"relationship\":\"Mother\",\"notes\":\"Allergy meds\"}");
        assertEq(201, createRes.statusCode(), "Create family member should return 201");
        Map<String, Object> created = JsonUtil.parseObject(createRes.body());
        @SuppressWarnings("unchecked")
        Map<String, Object> fm = (Map<String, Object>) created.get("familyMember");
        String id = String.valueOf(fm.get("id"));

        HttpResponse<String> editRes = request("PUT", "/api/family/" + id, token,
                "{\"name\":\"Priya S.\",\"relationship\":\"Mother\",\"notes\":\"Updated\"}");
        assertEq(200, editRes.statusCode(), "Update family member should return 200");
        return id;
    }

    @SuppressWarnings("unchecked")
    private static void testMedicinePriorityQueueAndRefill(String tokenA, String tokenB, String familyId) throws Exception {
        LocalDate today = LocalDate.now();
        String expiredDate = today.minusDays(3).toString();
        String soon7Date = today.plusDays(4).toString();
        String soon30Date = today.plusDays(20).toString();
        String safeDate = today.plusDays(90).toString();

        // Add medicines out of expiry order (including formula-injection payload in name for later CSV test)
        String idSafe = createMed(tokenA, "=SUM(A1:A2) Vitamin C", "Vitamins & Supplements", "", 20, 5, safeDate);
        String id30 = createMed(tokenA, "Cetirizine 10mg", "Allergy", familyId, 3, 5, soon30Date);
        String idExpired = createMed(tokenA, "Old Syrup", "Cold & Flu", "", 10, 2, expiredDate);
        String id7 = createMed(tokenA, "Eye Drops", "First Aid", familyId, 1, 2, soon7Date);

        // Verify PriorityQueue ordering in GET /api/medicines
        HttpResponse<String> listRes = request("GET", "/api/medicines", tokenA, null);
        assertEq(200, listRes.statusCode(), "List medicines should return 200");
        List<Map<String, Object>> meds = (List<Map<String, Object>>) JsonUtil.parseObject(listRes.body()).get("medicines");
        assertEq(4, meds.size(), "Should have 4 medicines");
        assertEq(idExpired, meds.get(0).get("id"), "PriorityQueue first item must be earliest expiry (expired)");
        assertEq(id7, meds.get(1).get("id"), "PriorityQueue second item must be 4-day expiry");
        assertEq(id30, meds.get(2).get("id"), "PriorityQueue third item must be 20-day expiry");
        assertEq(idSafe, meds.get(3).get("id"), "PriorityQueue fourth item must be 90-day expiry");

        // Verify safe delete of family member fails with 409 while assigned
        HttpResponse<String> unsafeDel = request("DELETE", "/api/family/" + familyId, tokenA, null);
        assertEq(409, unsafeDel.statusCode(), "Deleting family member with assigned meds must return 409");

        // Verify user isolation: User B cannot view or delete User A's medicine
        HttpResponse<String> crossGet = request("GET", "/api/medicines/" + id7, tokenB, null);
        assertEq(404, crossGet.statusCode(), "User B must not access User A's medicine");
        HttpResponse<String> crossDel = request("DELETE", "/api/medicines/" + id7, tokenB, null);
        assertEq(404, crossDel.statusCode(), "User B must not delete User A's medicine");

        // Refill Eye Drops from 1 to 6 and verify refillHistory
        HttpResponse<String> refillRes = request("PUT", "/api/medicines/" + id7, tokenA,
                "{\"quantity\":6,\"refillDate\":\"" + today + "\",\"refillNotes\":\"Bought new bottle\"}");
        assertEq(200, refillRes.statusCode(), "Refill update should return 200");
        HttpResponse<String> detailRes = request("GET", "/api/medicines/" + id7, tokenA, null);
        List<Map<String, Object>> history = (List<Map<String, Object>>) JsonUtil.parseObject(detailRes.body()).get("refillHistory");
        assertEq(2, history.size(), "Refill history should have 2 entries (initial + refill)");

        // Verify Alerts endpoint
        HttpResponse<String> alertsRes = request("GET", "/api/alerts/expiry", tokenA, null);
        Map<String, Object> alertsBody = JsonUtil.parseObject(alertsRes.body());
        assertEq(1, ((List<?>) alertsBody.get("expired")).size(), "Should have 1 expired");
        assertEq(1, ((List<?>) alertsBody.get("expiring7Days")).size(), "Should have 1 expiring in 7 days");
        assertEq(1, ((List<?>) alertsBody.get("expiring30Days")).size(), "Should have 1 expiring in 30 days");

        // Verify Low-stock endpoint (only Cetirizine has qty 3 <= min 5)
        HttpResponse<String> lowRes = request("GET", "/api/alerts/low-stock", tokenA, null);
        List<?> lowList = (List<?>) JsonUtil.parseObject(lowRes.body()).get("lowStock");
        assertEq(1, lowList.size(), "Should have 1 low-stock medicine after refilling Eye Drops");

        // Delete Old Syrup & verify PriorityQueue refreshes
        HttpResponse<String> delRes = request("DELETE", "/api/medicines/" + idExpired, tokenA, null);
        assertEq(200, delRes.statusCode(), "Delete medicine should return 200");
    }

    private static String createMed(String token, String name, String cat, String famId, int qty, int min, String exp) throws Exception {
        String json = String.format(
                "{\"name\":\"%s\",\"category\":\"%s\",\"familyMemberId\":\"%s\",\"quantity\":%d,\"minThreshold\":%d,\"expiryDate\":\"%s\"}",
                name, cat, famId, qty, min, exp);
        HttpResponse<String> res = request("POST", "/api/medicines", token, json);
        assertEq(201, res.statusCode(), "Create medicine should return 201");
        @SuppressWarnings("unchecked")
        Map<String, Object> med = (Map<String, Object>) JsonUtil.parseObject(res.body()).get("medicine");
        return String.valueOf(med.get("id"));
    }

    private static void testReportsAndCsvInjectionProtection(String token) throws Exception {
        HttpResponse<String> csvRes = request("GET", "/api/reports/export?type=inventory", token, null);
        assertEq(200, csvRes.statusCode(), "CSV export should return 200");
        String csv = csvRes.body();
        assertTrue(csv.contains("'=SUM(A1:A2) Vitamin C"), "CSV export must neutralize leading '=' with single quote");
    }

    @SuppressWarnings("unchecked")
    private static void testCsvPersistenceAfterRestart() throws Exception {
        HttpResponse<String> loginRes = request("POST", "/api/auth/login", null,
                "{\"email\":\"aarav@example.com\",\"password\":\"pass1234\"}");
        assertEq(200, loginRes.statusCode(), "User should persist in users.csv after restart");
        String token = String.valueOf(JsonUtil.parseObject(loginRes.body()).get("token"));

        HttpResponse<String> listRes = request("GET", "/api/medicines", token, null);
        List<Map<String, Object>> meds = (List<Map<String, Object>>) JsonUtil.parseObject(listRes.body()).get("medicines");
        assertTrue(meds.size() >= 3, "Medicines should persist in medicines.csv after restart");
    }

    @SuppressWarnings("unchecked")
    private static void testDuplicateDetection(String tokenA, String tokenB) throws Exception {
        String exp = LocalDate.now().plusDays(60).toString();
        String firstJson = String.format(
                "{\"name\":\"Ibuprofen 400mg\",\"category\":\"Pain Relief\",\"batchNumber\":\"IBU-01\",\"quantity\":10,\"minThreshold\":3,\"expiryDate\":\"%s\"}",
                exp);
        HttpResponse<String> r1 = request("POST", "/api/medicines", tokenA, firstJson);
        assertEq(201, r1.statusCode(), "First Ibuprofen should be created");

        // Same name & batch (case-insensitive + extra spaces) -> 409 Conflict
        String dupJson = String.format(
                "{\"name\":\"  ibuprofen   400MG \",\"category\":\"Pain Relief\",\"batchNumber\":\"ibu-01\",\"quantity\":5,\"minThreshold\":2,\"expiryDate\":\"%s\"}",
                exp);
        HttpResponse<String> rDup = request("POST", "/api/medicines", tokenA, dupJson);
        assertEq(409, rDup.statusCode(), "Duplicate medicine+batch should return 409");

        // Proceed with allowDuplicate: true -> 201
        String forceJson = String.format(
                "{\"name\":\"ibuprofen 400mg\",\"category\":\"Pain Relief\",\"batchNumber\":\"ibu-01\",\"quantity\":5,\"minThreshold\":2,\"expiryDate\":\"%s\",\"allowDuplicate\":true}",
                exp);
        HttpResponse<String> rForce = request("POST", "/api/medicines", tokenA, forceJson);
        assertEq(201, rForce.statusCode(), "allowDuplicate:true should allow separate record");

        // Different batch -> 201
        String diffBatchJson = String.format(
                "{\"name\":\"Ibuprofen 400mg\",\"category\":\"Pain Relief\",\"batchNumber\":\"IBU-02\",\"quantity\":8,\"minThreshold\":2,\"expiryDate\":\"%s\"}",
                exp);
        HttpResponse<String> rDiffBatch = request("POST", "/api/medicines", tokenA, diffBatchJson);
        assertEq(201, rDiffBatch.statusCode(), "Different batch should not trigger duplicate warning");

        // Different user -> 201
        HttpResponse<String> rUserB = request("POST", "/api/medicines", tokenB, firstJson);
        assertEq(201, rUserB.statusCode(), "Different user with same medicine+batch should succeed");
    }

    @SuppressWarnings("unchecked")
    private static void testActivityHistory(String tokenA, String tokenB) throws Exception {
        HttpResponse<String> resA = request("GET", "/api/activities", tokenA, null);
        assertEq(200, resA.statusCode(), "Activity history should return 200");
        List<Map<String, Object>> listA = (List<Map<String, Object>>) JsonUtil.parseObject(resA.body()).get("activities");
        assertTrue(listA.size() >= 5, "User A should have multiple activity records");
        assertTrue(!String.valueOf(listA.get(0).get("timestamp")).isEmpty(), "Activity must have timestamp");

        // Filter by type
        HttpResponse<String> filtered = request("GET", "/api/activities?type=MEDICINE_REFILLED", tokenA, null);
        List<Map<String, Object>> refilled = (List<Map<String, Object>>) JsonUtil.parseObject(filtered.body()).get("activities");
        assertTrue(!refilled.isEmpty(), "Filtered MEDICINE_REFILLED should return entries");
        assertEq("MEDICINE_REFILLED", refilled.get(0).get("activityType"), "Filtered type must match");

        // User isolation: User B only has their 1 Ibuprofen activity
        HttpResponse<String> resB = request("GET", "/api/activities", tokenB, null);
        List<Map<String, Object>> listB = (List<Map<String, Object>>) JsonUtil.parseObject(resB.body()).get("activities");
        assertEq(1, listB.size(), "User B must only see their own activity records");
    }

    @SuppressWarnings("unchecked")
    private static void testBulkCsvImport(String tokenA) throws Exception {
        HttpResponse<String> tplRes = request("GET", "/api/medicines/import/template", tokenA, null);
        assertEq(200, tplRes.statusCode(), "Import template should return 200");
        assertTrue(tplRes.body().contains("medicineName,category,familyMember"), "Template must contain required columns");

        // Invalid header rejection
        HttpResponse<String> badHdr = request("POST", "/api/medicines/import/preview", tokenA,
                "{\"csvContent\":\"wrong,col\\n1,2\"}");
        assertEq(400, badHdr.statusCode(), "Invalid CSV header must return 400");

        String future = LocalDate.now().plusDays(45).toString();
        String csv = "medicineName,category,familyMember,batchNumber,quantity,minimumStock,expiryDate,purchaseDate,notes\n"
                + "Aspirin 75mg,Pain Relief,General Household,ASP-1,15,5," + future + ",,Heart care\n"
                + "Ibuprofen 400mg,Pain Relief,,IBU-01,5,2," + future + ",,Duplicate row\n"
                + "BadDateMed,Other,,B-2,5,2,not-a-date,,Invalid date\n"
                + "BadFamMed,Other,NonExistentPerson,B-3,5,2," + future + ",,Invalid family\n";

        String previewJson = "{\"csvContent\":" + JsonUtil.toJson(csv) + "}";
        HttpResponse<String> prevRes = request("POST", "/api/medicines/import/preview", tokenA, previewJson);
        assertEq(200, prevRes.statusCode(), "Import preview should return 200");
        Map<String, Object> prev = JsonUtil.parseObject(prevRes.body());
        assertEq(2, ((Number) prev.get("validCount")).intValue(), "Should have 2 valid rows (Aspirin + duplicate Ibuprofen)");
        assertEq(2, ((Number) prev.get("invalidCount")).intValue(), "Should have 2 invalid rows");
        assertEq(1, ((Number) prev.get("duplicateCount")).intValue(), "Should detect 1 duplicate row");
        assertTrue(String.valueOf(prev.get("rejectedCsv")).contains("BadDateMed"), "Rejected CSV must contain invalid rows");

        // Confirm import skipping duplicates
        String confirmJson = "{\"csvContent\":" + JsonUtil.toJson(csv) + ",\"allowDuplicates\":false}";
        HttpResponse<String> confRes = request("POST", "/api/medicines/import/confirm", tokenA, confirmJson);
        assertEq(200, confRes.statusCode(), "Import confirm should return 200");
        Map<String, Object> conf = JsonUtil.parseObject(confRes.body());
        assertEq(1, ((Number) conf.get("importedCount")).intValue(), "Should import 1 non-duplicate valid row");
        assertEq(1, ((Number) conf.get("skippedDuplicates")).intValue(), "Should skip 1 duplicate row");
    }

    @SuppressWarnings("unchecked")
    private static void testBackupAndRestore(String tokenA) throws Exception {
        HttpResponse<String> expRes = request("GET", "/api/backup/export", tokenA, null);
        assertEq(200, expRes.statusCode(), "Backup export should return 200");
        String backupContent = expRes.body();
        assertTrue(backupContent.startsWith("# MEDIVAULT_BACKUP_V1"), "Backup must start with version marker");
        assertTrue(!backupContent.contains("passwordHash"), "Backup must never expose password hashes");

        // Invalid backup rejection
        HttpResponse<String> badPrev = request("POST", "/api/backup/preview", tokenA,
                "{\"backupContent\":\"INVALID CONTENT\"}");
        assertEq(400, badPrev.statusCode(), "Invalid backup must return 400");

        // Valid backup preview
        HttpResponse<String> prevRes = request("POST", "/api/backup/preview", tokenA,
                "{\"backupContent\":" + JsonUtil.toJson(backupContent) + "}");
        assertEq(200, prevRes.statusCode(), "Backup preview should return 200");
        Map<String, Object> prev = JsonUtil.parseObject(prevRes.body());
        assertTrue(((Number) prev.get("medicineCount")).intValue() >= 3, "Backup preview should count medicines");

        // Failed restore with malformed backup must leave existing data intact (rollback/transactional validation)
        HttpResponse<String> beforeMeds = request("GET", "/api/medicines", tokenA, null);
        int countBefore = ((List<?>) JsonUtil.parseObject(beforeMeds.body()).get("medicines")).size();
        HttpResponse<String> badRestore = request("POST", "/api/backup/restore", tokenA,
                "{\"backupContent\":\"# MEDIVAULT_BACKUP_V1\\nbroken\",\"mode\":\"replace\",\"allowDuplicates\":false}");
        assertEq(400, badRestore.statusCode(), "Malformed restore must fail with 400");
        HttpResponse<String> afterBadMeds = request("GET", "/api/medicines", tokenA, null);
        int countAfterBad = ((List<?>) JsonUtil.parseObject(afterBadMeds.body()).get("medicines")).size();
        assertEq(countBefore, countAfterBad, "Failed restore must not modify existing medicines");

        // Valid replace restore
        HttpResponse<String> restoreRes = request("POST", "/api/backup/restore", tokenA,
                "{\"backupContent\":" + JsonUtil.toJson(backupContent) + ",\"mode\":\"replace\",\"allowDuplicates\":false}");
        assertEq(200, restoreRes.statusCode(), "Valid replace restore should return 200");
        HttpResponse<String> afterRestoreMeds = request("GET", "/api/medicines", tokenA, null);
        int countAfterRestore = ((List<?>) JsonUtil.parseObject(afterRestoreMeds.body()).get("medicines")).size();
        assertEq(countBefore, countAfterRestore, "Restored medicine count must match backup");
    }

    @SuppressWarnings("unchecked")
    private static void testPurchaseHistory(String tokenA, String tokenB) throws Exception {
        HttpResponse<String> medsRes = request("GET", "/api/medicines", tokenA, null);
        List<Map<String, Object>> meds = (List<Map<String, Object>>) JsonUtil.parseObject(medsRes.body()).get("medicines");
        String medId = String.valueOf(meds.get(0).get("id"));
        String today = LocalDate.now().toString();

        String purchaseJson = String.format(
                "{\"medicineId\":\"%s\",\"quantityPurchased\":12,\"purchaseDate\":\"%s\",\"refillDate\":\"%s\",\"price\":\"150.50\",\"supplier\":\"Apollo Pharmacy\",\"notes\":\"Monthly stock\",\"updateStock\":true}",
                medId, today, today);
        HttpResponse<String> createRes = request("POST", "/api/purchases", tokenA, purchaseJson);
        assertEq(201, createRes.statusCode(), "Record purchase should return 201");

        HttpResponse<String> listRes = request("GET", "/api/purchases?supplier=Apollo", tokenA, null);
        assertEq(200, listRes.statusCode(), "List purchases should return 200");
        Map<String, Object> body = JsonUtil.parseObject(listRes.body());
        List<?> items = (List<?>) body.get("purchases");
        assertEq(1, items.size(), "Filtered supplier purchases should have 1 record");
        Map<String, Object> summary = (Map<String, Object>) body.get("summary");
        assertEq(12, ((Number) summary.get("totalQuantityPurchased")).intValue(), "Total quantity purchased should be 12");

        // User isolation: User B must not see User A's Apollo purchase
        HttpResponse<String> resB = request("GET", "/api/purchases?supplier=Apollo", tokenB, null);
        List<?> itemsB = (List<?>) JsonUtil.parseObject(resB.body()).get("purchases");
        assertEq(0, itemsB.size(), "User B must not see User A's purchases");
    }

    @SuppressWarnings("unchecked")
    private static void testCustomAlertSettings(String tokenA, String tokenB) throws Exception {
        HttpResponse<String> defRes = request("GET", "/api/settings/alerts", tokenA, null);
        assertEq(200, defRes.statusCode(), "Get alert settings should return 200");
        Map<String, Object> def = (Map<String, Object>) JsonUtil.parseObject(defRes.body()).get("settings");
        assertEq(true, def.get("enable7Days"), "Default enable7Days must be true");

        // Disable 7-day alerts and set customWarningDays=45 for User A
        String updateJson = "{\"enable7Days\":false,\"enable15Days\":true,\"enable30Days\":true,\"customWarningDays\":45,\"defaultLowStockThreshold\":4,\"lowStockAlertsEnabled\":true}";
        HttpResponse<String> putRes = request("PUT", "/api/settings/alerts", tokenA, updateJson);
        assertEq(200, putRes.statusCode(), "Update alert settings should return 200");

        // Verify User A's /api/alerts/expiry reflects disabled 7-day alerts
        HttpResponse<String> alertsA = request("GET", "/api/alerts/expiry", tokenA, null);
        List<?> exp7A = (List<?>) JsonUtil.parseObject(alertsA.body()).get("expiring7Days");
        assertEq(0, exp7A.size(), "Disabled 7-day alert period should return empty expiring7Days");

        // Verify User B still has default enable7Days=true
        HttpResponse<String> defB = request("GET", "/api/settings/alerts", tokenB, null);
        Map<String, Object> sB = (Map<String, Object>) JsonUtil.parseObject(defB.body()).get("settings");
        assertEq(true, sB.get("enable7Days"), "User B alert settings must remain isolated");
    }

    @SuppressWarnings("unchecked")
    private static void testAnalytics(String tokenA) throws Exception {
        HttpResponse<String> res = request("GET", "/api/analytics", tokenA, null);
        assertEq(200, res.statusCode(), "Analytics endpoint should return 200");
        Map<String, Object> body = JsonUtil.parseObject(res.body());
        assertTrue(((Number) body.get("totalActiveMedicines")).intValue() >= 3, "Analytics must count active medicines");
        assertTrue(!((List<?>) body.get("byCategory")).isEmpty(), "Analytics byCategory must not be empty");
        assertTrue(!((List<?>) body.get("monthlyAdditions")).isEmpty(), "Analytics monthlyAdditions must not be empty");
    }

    @SuppressWarnings("unchecked")
    private static void testArchiveRestoreAndPermanentDelete(String tokenA) throws Exception {
        String exp = LocalDate.now().plusDays(100).toString();
        String medId = createMed(tokenA, "ArchiveTestMed", "Other", "", 10, 2, exp);

        // Archive
        HttpResponse<String> archRes = request("POST", "/api/medicines/" + medId + "/archive", tokenA, "{}");
        assertEq(200, archRes.statusCode(), "Archive medicine should return 200");

        // Verify excluded from active list
        HttpResponse<String> activeRes = request("GET", "/api/medicines?search=ArchiveTestMed", tokenA, null);
        List<?> activeList = (List<?>) JsonUtil.parseObject(activeRes.body()).get("medicines");
        assertEq(0, activeList.size(), "Archived medicine must not appear in active inventory");

        // Verify present in archived list
        HttpResponse<String> listArch = request("GET", "/api/medicines/archived", tokenA, null);
        List<?> archList = (List<?>) JsonUtil.parseObject(listArch.body()).get("archived");
        assertEq(1, archList.size(), "Archived medicine must appear in /api/medicines/archived");

        // Restore
        HttpResponse<String> restRes = request("POST", "/api/medicines/" + medId + "/restore", tokenA, "{}");
        assertEq(200, restRes.statusCode(), "Restore medicine should return 200");
        HttpResponse<String> activeAfter = request("GET", "/api/medicines?search=ArchiveTestMed", tokenA, null);
        List<?> activeListAfter = (List<?>) JsonUtil.parseObject(activeAfter.body()).get("medicines");
        assertEq(1, activeListAfter.size(), "Restored medicine must reappear in active inventory");

        // Permanent delete
        HttpResponse<String> delRes = request("DELETE", "/api/medicines/" + medId, tokenA, null);
        assertEq(200, delRes.statusCode(), "Permanent delete should return 200");
    }

    private static void testPrintableReports(String tokenA) throws Exception {
        HttpResponse<String> famRep = request("GET", "/api/reports/family", tokenA, null);
        assertEq(200, famRep.statusCode(), "Family-wise report should return 200");
        HttpResponse<String> purRep = request("GET", "/api/reports/purchases", tokenA, null);
        assertEq(200, purRep.statusCode(), "Purchase history report should return 200");
    }

    private static HttpResponse<String> request(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(baseUrl + path));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertEq(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " | expected=" + expected + ", actual=" + actual);
        }
        passed++;
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
        passed++;
    }

    private static void deleteDirectory(Path dir) throws IOException {
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {}
            });
        }
    }
}
