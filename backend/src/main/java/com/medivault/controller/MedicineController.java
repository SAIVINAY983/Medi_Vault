package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.MedicineService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/medicines and /api/medicines/{id} endpoints.
 */
public class MedicineController implements HttpHandler {
    private final AuthService authService;
    private final MedicineService medicineService;

    public MedicineController(AuthService authService, MedicineService medicineService) {
        this.authService = authService;
        this.medicineService = medicineService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) return;

        User user = authService.authenticate(exchange);
        if (user == null) {
            HttpUtil.sendError(exchange, 401, "Unauthorized. Please log in.");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();

        try {
            if ("/api/medicines".equals(path)) {
                if ("GET".equals(method)) {
                    Map<String, String> q = HttpUtil.parseQueryParams(exchange);
                    List<Map<String, Object>> list = medicineService.listMedicines(
                            user.getId(), q.get("search"), q.get("category"), q.get("familyMemberId"), q.get("sort"));
                    HttpUtil.sendJson(exchange, 200, Map.of("medicines", list));
                } else if ("POST".equals(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                    Map<String, Object> created = medicineService.createMedicine(
                            user.getId(),
                            JsonUtil.getString(body, "name"),
                            JsonUtil.getString(body, "category"),
                            JsonUtil.getString(body, "familyMemberId"),
                            JsonUtil.getString(body, "batchNumber"),
                            JsonUtil.getInt(body, "quantity"),
                            JsonUtil.getInt(body, "minThreshold"),
                            JsonUtil.getString(body, "expiryDate"),
                            JsonUtil.getString(body, "purchaseDate"),
                            JsonUtil.getString(body, "notes"),
                            JsonUtil.getBoolean(body, "allowDuplicate"),
                            true
                    );
                    HttpUtil.sendJson(exchange, 201, Map.of("medicine", created));
                } else {
                    HttpUtil.sendError(exchange, 405, "Method not allowed.");
                }
                return;
            }

            if ("/api/medicines/archived".equals(path) && "GET".equals(method)) {
                HttpUtil.sendJson(exchange, 200, Map.of("archived", medicineService.listArchivedMedicines(user.getId())));
                return;
            }

            if (path.startsWith("/api/medicines/")) {
                String sub = path.substring("/api/medicines/".length()).trim();
                if (sub.endsWith("/archive") && "POST".equals(method)) {
                    String id = sub.substring(0, sub.length() - "/archive".length());
                    HttpUtil.sendJson(exchange, 200, Map.of("medicine", medicineService.archiveMedicine(user.getId(), id)));
                    return;
                }
                if (sub.endsWith("/restore") && "POST".equals(method)) {
                    String id = sub.substring(0, sub.length() - "/restore".length());
                    HttpUtil.sendJson(exchange, 200, Map.of("medicine", medicineService.restoreMedicine(user.getId(), id)));
                    return;
                }
                String id = sub;
                if (id.isEmpty() || id.contains("/")) {
                    HttpUtil.sendError(exchange, 404, "Medicine endpoint not found.");
                    return;
                }
                if ("GET".equals(method)) {
                    HttpUtil.sendJson(exchange, 200, medicineService.getMedicineDetail(user.getId(), id));
                } else if ("PUT".equals(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                    Map<String, Object> updated = medicineService.updateMedicine(
                            user.getId(),
                            id,
                            JsonUtil.getString(body, "name"),
                            JsonUtil.getString(body, "category"),
                            JsonUtil.getString(body, "familyMemberId"),
                            JsonUtil.getString(body, "batchNumber"),
                            JsonUtil.getInt(body, "quantity"),
                            JsonUtil.getInt(body, "minThreshold"),
                            JsonUtil.getString(body, "expiryDate"),
                            JsonUtil.getString(body, "purchaseDate"),
                            JsonUtil.getString(body, "notes"),
                            JsonUtil.getString(body, "refillDate"),
                            JsonUtil.getString(body, "refillNotes")
                    );
                    HttpUtil.sendJson(exchange, 200, Map.of("medicine", updated));
                } else if ("DELETE".equals(method)) {
                    medicineService.deleteMedicine(user.getId(), id);
                    HttpUtil.sendJson(exchange, 200, Map.of("message", "Medicine deleted successfully."));
                } else {
                    HttpUtil.sendError(exchange, 405, "Method not allowed.");
                }
                return;
            }

            HttpUtil.sendError(exchange, 404, "Endpoint not found.");
        } catch (MedicineService.DuplicateMedicineException e) {
            HttpUtil.sendJson(exchange, 409, Map.of(
                    "error", e.getMessage(),
                    "duplicate", e.getExistingMedicine()
            ));
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (SecurityException e) {
            HttpUtil.sendError(exchange, 404, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
