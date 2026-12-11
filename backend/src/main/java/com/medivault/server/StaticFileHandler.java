package com.medivault.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Serves static frontend files from the frontend/ directory so the entire app
 * can also be accessed from a single unified URL.
 */
public class StaticFileHandler implements HttpHandler {
    private final Path frontendRoot;

    public StaticFileHandler() {
        Path candidate = Paths.get("frontend").toAbsolutePath().normalize();
        if (!Files.isDirectory(candidate)) {
            candidate = Paths.get("..", "frontend").toAbsolutePath().normalize();
        }
        this.frontendRoot = candidate;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            exchange.close();
            return;
        }

        if (!Files.isDirectory(frontendRoot)) {
            byte[] msg = "Frontend directory not found.".getBytes();
            exchange.sendResponseHeaders(404, msg.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(msg);
            }
            return;
        }

        String rawPath = exchange.getRequestURI().getPath();
        if (rawPath == null || rawPath.equals("/")) {
            rawPath = "/index.html";
        }

        String relative = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
        Path target = frontendRoot.resolve(relative).normalize();
        if (!target.startsWith(frontendRoot) || !Files.isRegularFile(target)) {
            byte[] notFound = "Not Found".getBytes();
            exchange.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", detectContentType(target.getFileName().toString()));
        byte[] bytes = Files.readAllBytes(target);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String detectContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
        if (lower.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }
}
