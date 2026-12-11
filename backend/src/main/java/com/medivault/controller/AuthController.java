package com.medivault.controller;

import com.medivault.model.User;
import com.medivault.service.AuthService;
import com.medivault.util.HttpUtil;
import com.medivault.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles /api/auth/* endpoints.
 */
public class AuthController implements HttpHandler {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handlePreflight(exchange)) return;

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();

        try {
            if ("/api/auth/register".equals(path) && "POST".equals(method)) {
                handleRegister(exchange);
            } else if ("/api/auth/login".equals(path) && "POST".equals(method)) {
                handleLogin(exchange);
            } else if ("/api/auth/logout".equals(path) && "POST".equals(method)) {
                handleLogout(exchange);
            } else if ("/api/auth/me".equals(path) && "GET".equals(method)) {
                handleMe(exchange);
            } else {
                HttpUtil.sendError(exchange, 404, "Auth endpoint not found.");
            }
        } catch (IllegalArgumentException e) {
            HttpUtil.sendError(exchange, 400, e.getMessage());
        } catch (IllegalStateException e) {
            HttpUtil.sendError(exchange, 409, e.getMessage());
        } catch (SecurityException e) {
            HttpUtil.sendError(exchange, 401, e.getMessage());
        } catch (Exception e) {
            HttpUtil.sendError(exchange, 500, "Internal server error.");
        }
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
        String fullName = JsonUtil.getString(body, "fullName");
        String householdName = JsonUtil.getString(body, "householdName");
        String email = JsonUtil.getString(body, "email");
        String password = body.get("password") == null ? null : String.valueOf(body.get("password"));

        AuthService.AuthResult result = authService.register(fullName, householdName, email, password);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("token", result.token());
        resp.put("user", result.user().toPublicMap());
        HttpUtil.sendJson(exchange, 201, resp);
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        Map<String, Object> body = JsonUtil.parseObject(HttpUtil.readBody(exchange));
        String email = JsonUtil.getString(body, "email");
        String password = body.get("password") == null ? null : String.valueOf(body.get("password"));

        AuthService.AuthResult result = authService.login(email, password);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("token", result.token());
        resp.put("user", result.user().toPublicMap());
        HttpUtil.sendJson(exchange, 200, resp);
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        String token = HttpUtil.extractBearerToken(exchange);
        authService.logout(token);
        HttpUtil.sendJson(exchange, 200, Map.of("message", "Logged out successfully."));
    }

    private void handleMe(HttpExchange exchange) throws IOException {
        User user = authService.authenticate(exchange);
        if (user == null) {
            HttpUtil.sendError(exchange, 401, "Unauthorized. Please log in.");
            return;
        }
        HttpUtil.sendJson(exchange, 200, Map.of("user", user.toPublicMap()));
    }
}
