package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.ReportService;
import com.medivault.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/reports/* endpoints.
 */
public class ReportController implements HttpHandler {
    private final AuthService authService;
    private final ReportService reportService;

    public ReportController(AuthService authService, ReportService reportService) {
        this.authService = authService;
        this.reportService = reportService;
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
        if ("/api/reports/inventory".equals(path)) {
            sendReportJson(exchange, user.getId(), "inventory");
        } else if ("/api/reports/expired".equals(path)) {
            sendReportJson(exchange, user.getId(), "expired");
        } else if ("/api/reports/upcoming".equals(path)) {
            sendReportJson(exchange, user.getId(), "upcoming");
        } else if ("/api/reports/low-stock".equals(path)) {
            sendReportJson(exchange, user.getId(), "low-stock");
        } else if ("/api/reports/family".equals(path)) {
            sendReportJson(exchange, user.getId(), "family");
        } else if ("/api/reports/purchases".equals(path)) {
            sendReportJson(exchange, user.getId(), "purchases");
        } else if ("/api/reports/export".equals(path)) {
            Map<String, String> q = HttpUtil.parseQueryParams(exchange);
            String type = q.getOrDefault("type", "inventory");
            String csv = reportService.exportCsv(user.getId(), type);
            String filename = "medivault-" + type.replaceAll("[^a-zA-Z0-9-]", "") + "-" + LocalDate.now() + ".csv";
            HttpUtil.sendCsv(exchange, filename, csv);
        } else {
            HttpUtil.sendError(exchange, 404, "Report endpoint not found.");
        }
    }

    private void sendReportJson(HttpExchange exchange, String userId, String type) throws IOException {
        List<Map<String, Object>> items = reportService.getReport(userId, type);
        HttpUtil.sendJson(exchange, 200, Map.of("type", type, "count", items.size(), "items", items));
    }
}
