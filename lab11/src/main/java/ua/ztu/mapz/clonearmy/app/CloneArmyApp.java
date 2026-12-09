package ua.ztu.mapz.clonearmy.app;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ua.ztu.mapz.clonearmy.domain.CommandType;
import ua.ztu.mapz.clonearmy.domain.GameSession;
import ua.ztu.mapz.clonearmy.domain.Level;
import ua.ztu.mapz.clonearmy.domain.SessionEvent;
import ua.ztu.mapz.clonearmy.domain.TransitionRejectedException;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Легкий HTTP-сервер контейнера ServerApplication (Лаб. 9, Лаб. 11).
 * GET  /health                        — перевірка працездатності
 * POST /sessions/{id}                 — створення сеансу з демонстраційним рівнем
 * POST /sessions/{id}/{event}         — застосування події машини станів GameSession
 * POST /sessions/{id}/COMMAND/{type}  — подання команди гравця на наступний такт
 * GET  /sessions/{id}                 — поточний стан сеансу та журнал переходів
 */
public class CloneArmyApp {
    private final Map<String, GameSession> sessions = new ConcurrentHashMap<>();
    private final SessionEventLog log;

    public CloneArmyApp(SessionEventLog log) {
        this.log = log;
    }

    public static void main(String[] args) throws IOException {
        String dbUrl = System.getenv("DB_URL");
        SessionEventLog log = (dbUrl == null || dbUrl.isBlank())
                ? new InMemorySessionEventLog()
                : new JdbcSessionEventLog(dbUrl, System.getenv("DB_USER"), System.getenv("DB_PASSWORD"));
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        new CloneArmyApp(log).start(port);
        System.out.println("Сервер Clone Army запущено на порту " + port
                + (dbUrl == null || dbUrl.isBlank() ? " (журнал у памʼяті)" : " (PostgreSQL)"));
    }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", ex -> send(ex, 200, "{\"status\":\"OK\"}"));
        server.createContext("/sessions/", this::handleSession);
        server.start();
        return server;
    }

    private void handleSession(HttpExchange ex) throws IOException {
        String[] parts = ex.getRequestURI().getPath().split("/");
        if (parts.length < 3 || parts[2].isBlank()) {
            send(ex, 404, "{\"error\":\"Сеанс не вказано\"}");
            return;
        }
        String id = parts[2];
        String method = ex.getRequestMethod();

        if ("GET".equals(method) && parts.length == 3) {
            GameSession existing = sessions.get(id);
            if (existing == null) {
                send(ex, 404, "{\"error\":\"Сеанс не знайдено\"}");
                return;
            }
            send(ex, 200, toJson(id, existing));
            return;
        }

        GameSession session = sessions.computeIfAbsent(id, k -> new GameSession(demoLevel()));
        if ("POST".equals(method) && parts.length == 3) {
            send(ex, 201, toJson(id, session));
            return;
        }

        if ("POST".equals(method) && parts.length == 5 && "COMMAND".equals(parts[3])) {
            try {
                CommandType action = CommandType.valueOf(parts[4]);
                session.submitPlayerCommand(action);
                log.append(id, "COMMAND:" + action.name(), session.getState().name());
                send(ex, 200, toJson(id, session));
            } catch (IllegalArgumentException e) {
                send(ex, 400, "{\"error\":\"Невідома команда: " + parts[4] + "\"}");
            } catch (IllegalStateException e) {
                send(ex, 409, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
            return;
        }

        if ("POST".equals(method) && parts.length == 4) {
            try {
                SessionEvent event = SessionEvent.valueOf(parts[3]);
                session.fire(event);
                log.append(id, event.name(), session.getState().name());
                send(ex, 200, toJson(id, session));
            } catch (IllegalArgumentException e) {
                send(ex, 400, "{\"error\":\"Невідома подія: " + parts[3] + "\"}");
            } catch (TransitionRejectedException | IllegalStateException e) {
                send(ex, 409, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
            return;
        }

        send(ex, 405, "{\"error\":\"Непідтримуваний метод або маршрут\"}");
    }

    private static Level demoLevel() {
        Level level = new Level(3, 1);
        level.placeTile(0, 0, "START");
        level.placeTile(2, 0, "GOAL");
        return level;
    }

    private String toJson(String id, GameSession session) {
        return "{\"id\":\"" + escapeJson(id)
                + "\",\"state\":\"" + session.getState()
                + "\",\"status\":\"" + session.getStatus()
                + "\",\"currentTick\":" + session.getCurrentTick()
                + ",\"roundNumber\":" + session.getRoundNumber()
                + ",\"goalReached\":" + session.isGoalReached()
                + ",\"history\":\"" + escapeJson(String.join("; ", log.history(id))) + "\"}";
    }

    private static String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void send(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
