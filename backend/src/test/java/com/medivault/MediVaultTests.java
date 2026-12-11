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
        assertEq(3, meds.size(), "3 remaining medicines should persist in medicines.csv after restart");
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
