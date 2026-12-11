package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.FamilyService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/family and /api/family/{id} endpoints.
 */
public class FamilyController implements HttpHandler {
    private final AuthService authService;
    private final FamilyService familyService;

    public FamilyController(AuthService authService, FamilyService familyService) {
        this.authService = authService;
        this.familyService = familyService;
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
            if ("/api/family".equals(path)) {
                if ("GET".equals(method)) {
                    List<Map<String, Object>> members = familyService.listFamilyMembers(user.getId());
                    HttpUtil.sendJson(exchange, 200, Map.of("familyMembers", members));
                } else if ("POST".equals(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                    Map<String, Object> created = familyService.createFamilyMember(
                            user.getId(),
                            JsonUtil.getString(body, "name"),
                            JsonUtil.getString(body, "relationship"),
                            JsonUtil.getString(body, "notes")
                    );
                    HttpUtil.sendJson(exchange, 201, Map.of("familyMember", created));
                } else {
                    HttpUtil.sendError(exchange, 405, "Method not allowed.");
                }
                return;
            }

            if (path.startsWith("/api/family/")) {
                String id = path.substring("/api/family/".length()).trim();
                if (id.isEmpty() || id.contains("/")) {
                    HttpUtil.sendError(exchange, 404, "Family endpoint not found.");
                    return;
                }
                if ("PUT".equals(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                    Map<String, Object> updated = familyService.updateFamilyMember(
                            user.getId(),
                            id,
                            JsonUtil.getString(body, "name"),
                            JsonUtil.getString(body, "relationship"),
                            JsonUtil.getString(body, "notes")
                    );
                    HttpUtil.sendJson(exchange, 200, Map.of("familyMember", updated));
                } else if ("DELETE".equals(method)) {
                    familyService.deleteFamilyMember(user.getId(), id);
                    HttpUtil.sendJson(exchange, 200, Map.of("message", "Family member deleted."));
                } else {
                    HttpUtil.sendError(exchange, 405, "Method not allowed.");
                }
                return;
            }

            HttpUtil.sendError(exchange, 404, "Endpoint not found.");
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (IllegalStateException e) {
            HttpUtil.sendError(exchange, 409, e.getMessage());
        } catch (SecurityException e) {
            HttpUtil.sendError(exchange, 404, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
