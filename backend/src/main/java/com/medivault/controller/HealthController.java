package com.medivault.controller;

import com.medivault.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health check endpoint for Render and local verification.
 */
public class HealthController implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) return;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        body.put("service", "MediVault Java Backend");
        body.put("timestamp", Instant.now().toString());
        HttpUtil.sendJson(exchange, 200, body);
    }
}
