package com.planner.route_planner_api.feature.planning.geo_provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

// A tiny HTTP server stands in for OSRM and remembers the X-API-Key header of the last request
class OsrmAPITest {

    private HttpServer server;
    private final AtomicReference<String> receivedKey = new AtomicReference<>();
    private String baseUrl;

    @BeforeEach
    void startFakeOsrm() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);   // port 0: any free port
        server.createContext("/", exchange -> {
            receivedKey.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            byte[] body = "{\"code\":\"Ok\",\"routes\":[{\"geometry\":\"abc\",\"duration\":60.0}]}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopFakeOsrm() {
        server.stop(0);
    }

    @Test
    void sendsTheApiKeyHeaderWhenConfigured() {
        new OsrmAPI(new OsrmProperties(baseUrl, "test-key")).routeBetween(43.64, -79.39, 43.65, -79.38);
        assertEquals("test-key", receivedKey.get());
    }

    @Test
    void sendsNoHeaderWhenTheKeyIsBlank() {
        new OsrmAPI(new OsrmProperties(baseUrl, "")).routeBetween(43.64, -79.39, 43.65, -79.38);
        assertNull(receivedKey.get());
    }
}
