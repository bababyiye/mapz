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
 * Інтеграційні тести HTTP-ендпоїнтів CloneArmyApp та веб-інтерфейсу гри.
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
        HttpResponse<String> health = get("/health");
        assertEquals(200, health.statusCode());
        assertTrue(health.body().contains("OK"));

        HttpResponse<String> notFound = get("/sessions/missing");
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

        HttpResponse<String> state = get("/sessions/s1");
        assertEquals(200, state.statusCode());
        assertTrue(state.body().contains("START -> Simulating"));
        assertTrue(state.body().contains("ADVANCE_TICK -> Simulating"));
    }

    @Test
    @DisplayName("Веб-інтерфейс гри / та ігровий API /api/game/* проходять цикл раундів, клонування й паузи [H]")
    void webGameUiAndLiveGameplayApiFlow() throws Exception {
        HttpResponse<String> html = get("/");
        assertEquals(200, html.statusCode());
        assertTrue(html.body().contains("<canvas id=\"gameCanvas\""));

        HttpResponse<String> newGame = post("/api/game/new?level=training");
        assertEquals(200, newGame.statusCode());
        assertTrue(newGame.body().contains("\"levelKey\":\"training\""));
        assertTrue(newGame.body().contains("\"state\":\"Simulating\""));

        // Крокуємо на перемикач B (4 кроки вправо)
        for (int i = 0; i < 4; i++) {
            HttpResponse<String> step = post("/api/game/tick?action=MoveRight");
            assertEquals(200, step.statusCode());
        }

        // Пауза та відновлення [H]
        HttpResponse<String> paused = post("/api/game/pause");
        assertEquals(200, paused.statusCode());
        assertTrue(paused.body().contains("\"state\":\"Paused\""));
        assertTrue(paused.body().contains("\"historyState\":\"Simulating\""));

        HttpResponse<String> resumed = post("/api/game/pause");
        assertEquals(200, resumed.statusCode());
        assertTrue(resumed.body().contains("\"state\":\"Simulating\""));

        // Створюємо Клона #1 достроково
        HttpResponse<String> nextRound = post("/api/game/next-round");
        assertEquals(200, nextRound.statusCode());
        assertTrue(nextRound.body().contains("\"roundNumber\":2"));
        assertTrue(nextRound.body().contains("\"durationTicks\":4"));

        // Чекаємо 4 такти, щоб Клон #1 став на перемикач, і проходимо до фінішу
        for (int i = 0; i < 4; i++) {
            post("/api/game/tick?action=Idle");
        }
        HttpResponse<String> finalTick = null;
        for (int i = 0; i < 11; i++) {
            finalTick = post("/api/game/tick?action=MoveRight");
        }
        assertTrue(finalTick.body().contains("\"state\":\"Completed\""));
        assertTrue(finalTick.body().contains("\"playthrough\":{\"checksum\":"));

        HttpResponse<String> published = post("/api/game/publish");
        assertEquals(200, published.statusCode());
        assertTrue(published.body().contains("\"status\":\"Published\""));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
