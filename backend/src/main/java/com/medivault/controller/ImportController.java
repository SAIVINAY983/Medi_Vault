package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.ImportService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * Handles /api/medicines/import/* endpoints.
 */
public class ImportController implements HttpHandler {
    private final AuthService authService;
    private final ImportService importService;

    public ImportController(AuthService authService, ImportService importService) {
        this.authService = authService;
        this.importService = importService;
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
            if ("/api/medicines/import/template".equals(path) && "GET".equals(method)) {
                HttpUtil.sendCsv(exchange, "medivault-import-template.csv", importService.getTemplateCsv());
            } else if ("/api/medicines/import/preview".equals(path) && "POST".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                String csv = body.get("csvContent") == null ? "" : String.valueOf(body.get("csvContent"));
                HttpUtil.sendJson(exchange, 200, importService.previewImport(user.getId(), csv));
            } else if ("/api/medicines/import/confirm".equals(path) && "POST".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                String csv = body.get("csvContent") == null ? "" : String.valueOf(body.get("csvContent"));
                boolean allowDuplicates = JsonUtil.getBoolean(body, "allowDuplicates");
                HttpUtil.sendJson(exchange, 200, importService.confirmImport(user.getId(), csv, allowDuplicates));
            } else {
                HttpUtil.sendError(exchange, 404, "Import endpoint not found.");
            }
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
