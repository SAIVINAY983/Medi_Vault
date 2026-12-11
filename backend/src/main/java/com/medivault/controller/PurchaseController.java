package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.service.PurchaseService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/**
 * Handles /api/purchases endpoint.
 */
public class PurchaseController implements HttpHandler {
    private final AuthService authService;
    private final PurchaseService purchaseService;

    public PurchaseController(AuthService authService, PurchaseService purchaseService) {
        this.authService = authService;
        this.purchaseService = purchaseService;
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
                Map<String, String> q = HttpUtil.parseQueryParams(exchange);
                HttpUtil.sendJson(exchange, 200, purchaseService.listPurchases(
                        user.getId(), q.get("medicineId"), q.get("supplier"), q.get("from"), q.get("to")));
            } else if ("POST".equals(method)) {
                Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
                boolean updateStock = !body.containsKey("updateStock") || JsonUtil.getBoolean(body, "updateStock");
                Map<String, Object> created = purchaseService.recordPurchase(
                        user.getId(),
                        JsonUtil.getString(body, "medicineId"),
                        JsonUtil.getInt(body, "quantityPurchased"),
                        JsonUtil.getString(body, "purchaseDate"),
                        JsonUtil.getString(body, "refillDate"),
                        JsonUtil.getString(body, "price"),
                        JsonUtil.getString(body, "supplier"),
                        JsonUtil.getString(body, "notes"),
                        updateStock
                );
                HttpUtil.sendJson(exchange, 201, Map.of("purchase", created));
            } else {
                HttpUtil.sendError(exchange, 405, "Method not allowed.");
            }
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (SecurityException e) {
            HttpUtil.sendError(exchange, 404, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }
}
