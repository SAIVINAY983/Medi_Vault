package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AlertService;
import com.medivault.service.AuthService;
import com.medivault.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * Handles /api/alerts/* and /api/dashboard endpoints.
 */
public class AlertController implements HttpHandler {
    private final AuthService authService;
    private final AlertService alertService;

    public AlertController(AuthService authService, AlertService alertService) {
        this.authService = authService;
        this.alertService = alertService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) return;

        User user = authService.authenticate(exchange);
        if (user == null) {
            HttpUtil.sendError(exchange, 401, "Unauthorized. Please log in.");
            return;
        }

        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtil.sendError(exchange, 405, "Method not allowed.");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        if ("/api/alerts/expiry".equals(path)) {
            HttpUtil.sendJson(exchange, 200, alertService.getExpiryAlerts(user.getId()));
        } else if ("/api/alerts/low-stock".equals(path)) {
            HttpUtil.sendJson(exchange, 200, Map.of("lowStock", alertService.getLowStockAlerts(user.getId())));
        } else if ("/api/dashboard".equals(path)) {
            HttpUtil.sendJson(exchange, 200, alertService.getDashboardSummary(user.getId()));
        } else {
            HttpUtil.sendError(exchange, 404, "Alert endpoint not found.");
        }
    }
}
