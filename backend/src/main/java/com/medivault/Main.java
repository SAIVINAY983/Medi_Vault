package com.medivault;

import com.medivault.repository.CsvStore;
import com.medivault.server.HttpServerConfig;

import java.io.IOException;

/**
 * Entry point for the MediVault Core Java HTTP Server.
 */
public class Main {
    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        CsvStore store = new CsvStore();
        HttpServerConfig serverConfig = new HttpServerConfig(port, store);
        serverConfig.start();
        System.out.println("MediVault Java Backend listening on 0.0.0.0:" + port
                + " | DATA_DIR=" + store.getDataDir().toAbsolutePath());
    }

    private static int resolvePort() {
        String portEnv = System.getenv("PORT");
        if (portEnv != null && !portEnv.isBlank()) {
            try {
                return Integer.parseInt(portEnv.trim());
            } catch (NumberFormatException ignored) {
                // fallback to default
            }
        }
        return 8080;
    }
}
