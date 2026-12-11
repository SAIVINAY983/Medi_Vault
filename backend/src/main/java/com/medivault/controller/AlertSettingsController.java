package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AlertSettingsService;
import com.medivault.service.AuthService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * Handles /api/settings/alerts endpoint.
 */
public class AlertSettingsController implements HttpHandler {
    private final AuthService authService;
    private final AlertSettingsService settingsService;

    public AlertSettingsController(AuthService authService, AlertSettingsService settingsService) {
        this.authService = authService;
        this.settingsService = settingsService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) return;

        User user = authService.authenticate(exchange);
        if (user == null) {
            HttpUtil.sendError(exchange, 401, "Unauthorized. Please log in.");
            return;
        }

        String method = exchange.getRequestMethod().toUpperCase();
        try {
            if ("GET".equals(method)) {
                HttpUtil.sendJson(exchange, 200, Map.of("settings", settingsService.getSettings(user.getId()).toMap()));
            } else if ("PUT".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                Map<String, Object> updated = settingsService.updateSettings(
                        user.getId(),
                        JsonUtil.getBoolean(body, "enable7Days"),
                        JsonUtil.getBoolean(body, "enable15Days"),
                        JsonUtil.getBoolean(body, "enable30Days"),
                        JsonUtil.getInt(body, "customWarningDays"),
                        JsonUtil.getInt(body, "defaultLowStockThreshold"),
                        JsonUtil.getBoolean(body, "lowStockAlertsEnabled")
                );
                HttpUtil.sendJson(exchange, 200, Map.of("settings", updated));
            } else {
                HttpUtil.sendError(exchange, 405, "Method not allowed.");
            }
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
