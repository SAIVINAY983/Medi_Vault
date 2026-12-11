package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AnalyticsService;
import com.medivault.service.AuthService;
import com.medivault.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

/**
 * Handles GET /api/analytics endpoint.
 */
public class AnalyticsController implements HttpHandler {
    private final AuthService authService;
    private final AnalyticsService analyticsService;

    public AnalyticsController(AuthService authService, AnalyticsService analyticsService) {
        this.authService = authService;
        this.analyticsService = analyticsService;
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

        HttpUtil.sendJson(exchange, 200, analyticsService.getAnalytics(user.getId()));
    }
}
