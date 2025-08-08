package com.example.ratelimiter.config;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * A simple HTTP server to expose an API for updating rate limiter configurations.
 */
public class ConfigHttpServer {

    private final HttpServer server;
    private final Gson gson = new Gson();

    /**
     * Constructor for ConfigHttpServer.
     *
     * @param port The port to listen on
     * @throws IOException If the server cannot be started
     */
    public ConfigHttpServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/config/", new ConfigHandler());
        server.setExecutor(null); // creates a default executor
    }

    /**
     * Starts the HTTP server.
     */
    public void start() {
        server.start();
        System.out.println("Config server started on port " + server.getAddress().getPort());
    }

    /**
     * Stops the HTTP server.
     */
    public void stop() {
        server.stop(0);
        System.out.println("Config server stopped.");
    }

    /**
     * HTTP handler for the /config/ endpoint.
     */
    private class ConfigHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if ("POST".equals(exchange.getRequestMethod())) {
                    handlePostRequest(exchange);
                } else {
                    sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, "Internal Server Error");
            }
        }

        private void handlePostRequest(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String[] pathParts = path.split("/");

            if (pathParts.length != 3) {
                sendResponse(exchange, 400, "Bad Request: Invalid path format. Expected /config/{limiterId}");
                return;
            }

            String limiterId = pathParts[2];

            // Parse the request body
            try (InputStreamReader reader = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8)) {
                RateLimiterConfig newConfig = gson.fromJson(reader, RateLimiterConfig.class);
                if (newConfig == null) {
                    sendResponse(exchange, 400, "Bad Request: Empty or invalid JSON body");
                    return;
                }

                // Update the configuration
                ConfigManager.getInstance().updateConfig(limiterId, newConfig);

                String response = "Configuration updated successfully for " + limiterId;
                sendResponse(exchange, 200, response);
            }
        }

        private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
            exchange.sendResponseHeaders(statusCode, response.getBytes(StandardCharsets.UTF_8).length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
