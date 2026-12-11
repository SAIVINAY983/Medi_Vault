package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.ActivityService;
import com.medivault.service.AuthService;
import com.medivault.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles GET /api/activities endpoint.
 */
public class ActivityController implements HttpHandler {
    private final AuthService authService;
    private final ActivityService activityService;

    public ActivityController(AuthService authService, ActivityService activityService) {
        this.authService = authService;
        this.activityService = activityService;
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

        Map<String, String> q = HttpUtil.parseQueryParams(exchange);
        List<Map<String, Object>> activities = activityService.listActivities(
                user.getId(),
                q.get("search"),
                q.get("type"),
                q.get("from"),
                q.get("to")
        );
        HttpUtil.sendJson(exchange, 200, Map.of("activities", activities));
    }
}
