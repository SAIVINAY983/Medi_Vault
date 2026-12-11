package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.BackupService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

/**
 * Handles /api/backup/* endpoints.
 */
public class BackupController implements HttpHandler {
    private final AuthService authService;
    private final BackupService backupService;

    public BackupController(AuthService authService, BackupService backupService) {
        this.authService = authService;
        this.backupService = backupService;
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
            if ("/api/backup/export".equals(path) && "GET".equals(method)) {
                String content = backupService.exportBackup(user.getId());
                String filename = "medivault-backup-" + LocalDate.now() + ".csv";
                HttpUtil.sendCsv(exchange, filename, content);
            } else if ("/api/backup/preview".equals(path) && "POST".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                String content = body.get("backupContent") == null ? "" : String.valueOf(body.get("backupContent"));
                HttpUtil.sendJson(exchange, 200, backupService.previewBackup(user.getId(), content));
            } else if ("/api/backup/restore".equals(path) && "POST".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                String content = body.get("backupContent") == null ? "" : String.valueOf(body.get("backupContent"));
                String mode = JsonUtil.getString(body, "mode");
                boolean allowDuplicates = JsonUtil.getBoolean(body, "allowDuplicates");
                HttpUtil.sendJson(exchange, 200, backupService.restoreBackup(user.getId(), content, mode, allowDuplicates));
            } else {
                HttpUtil.sendError(exchange, 404, "Backup endpoint not found.");
            }
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (IllegalStateException e) {
            HttpUtil.sendError(exchange, 500, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
