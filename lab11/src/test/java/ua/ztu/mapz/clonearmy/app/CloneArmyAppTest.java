package ua.ztu.mapz.clonearmy.app;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Інтеграційний тест HTTP-ендпоїнтів CloneArmyApp та InMemorySessionEventLog.
 */
class CloneArmyAppTest {
    private HttpServer server;
    private int port;
    private HttpClient client;

    @BeforeEach
    void setUp() throws Exception {
        InMemorySessionEventLog log = new InMemorySessionEventLog();
        server = new CloneArmyApp(log).start(0);
        port = server.getAddress().getPort();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("HTTP-ендпоїнти /health та /sessions/{id} коректно виконують переходи та відхиляють заборонені")
    void healthAndSessionLifecycleEndpoints() throws Exception {
        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, health.statusCode());
        assertTrue(health.body().contains("OK"));

        HttpResponse<String> notFound = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/sessions/missing")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, notFound.statusCode());

        HttpResponse<String> started = post("/sessions/s1/START");
        assertEquals(200, started.statusCode());
        assertTrue(started.body().contains("\"state\":\"Simulating\""));

        HttpResponse<String> cmd = post("/sessions/s1/COMMAND/MoveRight");
        assertEquals(200, cmd.statusCode());

        HttpResponse<String> tick = post("/sessions/s1/ADVANCE_TICK");
        assertEquals(200, tick.statusCode());
        assertTrue(tick.body().contains("\"currentTick\":1"));

        HttpResponse<String> rejected = post("/sessions/s1/RESUME");
        assertEquals(409, rejected.statusCode());

        HttpResponse<String> unknownEvent = post("/sessions/s1/UNKNOWN_EVENT");
        assertEquals(400, unknownEvent.statusCode());

        HttpResponse<String> state = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/sessions/s1")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, state.statusCode());
        assertTrue(state.body().contains("START -> Simulating"));
        assertTrue(state.body().contains("ADVANCE_TICK -> Simulating"));
    }

    private HttpResponse<String> post(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
