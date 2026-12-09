package ua.ztu.mapz.clonearmy.app;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ua.ztu.mapz.clonearmy.domain.Clone;
import ua.ztu.mapz.clonearmy.domain.CommandType;
import ua.ztu.mapz.clonearmy.domain.GameSession;
import ua.ztu.mapz.clonearmy.domain.Level;
import ua.ztu.mapz.clonearmy.domain.Playthrough;
import ua.ztu.mapz.clonearmy.domain.SessionEvent;
import ua.ztu.mapz.clonearmy.domain.SessionState;
import ua.ztu.mapz.clonearmy.domain.TransitionRejectedException;
import ua.ztu.mapz.clonearmy.domain.UserAccount;
import ua.ztu.mapz.clonearmy.domain.UserRole;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Веб-сервер ігрового клієнта «Clone Army» та REST API машини станів.
 * GET  / та /play              — інтерактивний HTML5 Canvas клієнт гри
 * GET  /health                 — перевірка працездатності
 * POST /api/game/new           — запуск нової ігрової сесії (citadel | training)
 * GET  /api/game/state         — поточний знімок стану рівня, гравця та клонів
 * POST /api/game/tick          — виконання 1 такту симуляції з командою гравця
 * POST /api/game/next-round    — завершення раунду та створення клона (T7 -> T8 -> T1 або T10)
 * POST /api/game/restart       — перезапис поточного раунду (T5/T6 -> T1)
 * POST /api/game/pause         — пауза/відновлення через історію [H] (T3 / T4)
 * POST /api/game/publish       — серверна верифікація SHA-256 і публікація (UC8)
 * POST /sessions/{id}/{event}  — низькорівневий API переходів для CI-димового тесту
 */
public class CloneArmyApp {
    private static final String LIVE_SESSION_KEY = "live-game";
    private final Map<String, GameSession> sessions = new ConcurrentHashMap<>();
    private final SessionEventLog log;
    private volatile String currentLevelKey = "citadel";
    private volatile GameSession liveSession;

    public CloneArmyApp(SessionEventLog log) {
        this.log = log;
        initLiveGame("citadel");
    }

    public static void main(String[] args) throws IOException {
        String dbUrl = System.getenv("DB_URL");
        SessionEventLog log = (dbUrl == null || dbUrl.isBlank())
                ? new InMemorySessionEventLog()
                : new JdbcSessionEventLog(dbUrl, System.getenv("DB_USER"), System.getenv("DB_PASSWORD"));
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        new CloneArmyApp(log).start(port);
        System.out.println("Гру «Clone Army» запущено на http://localhost:" + port + "/"
                + (dbUrl == null || dbUrl.isBlank() ? " (журнал у памʼяті)" : " (PostgreSQL)"));
    }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handleRoot);
        server.createContext("/play", this::handleRoot);
        server.createContext("/health", ex -> sendJson(ex, 200, "{\"status\":\"OK\"}"));
        server.createContext("/api/game/", this::handleGameApi);
        server.createContext("/sessions/", this::handleSession);
        server.start();
        return server;
    }

    private void handleRoot(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (!"/".equals(path) && !"/play".equals(path)) {
            sendJson(ex, 404, "{\"error\":\"Маршрут не знайдено\"}");
            return;
        }
        try (InputStream is = CloneArmyApp.class.getResourceAsStream("/web/index.html")) {
            if (is == null) {
                sendJson(ex, 500, "{\"error\":\"Ресурс /web/index.html не знайдено\"}");
                return;
            }
            byte[] html = is.readAllBytes();
            ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, html.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(html);
            }
        }
    }

    private synchronized void handleGameApi(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getRawQuery();
        String method = ex.getRequestMethod();

        try {
            if ("GET".equals(method) && "/api/game/state".equals(path)) {
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/new".equals(path)) {
                String levelParam = queryParam(query, "level", currentLevelKey);
                initLiveGame(levelParam);
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/tick".equals(path)) {
                String actionName = queryParam(query, "action", "Idle");
                CommandType action = CommandType.valueOf(actionName);
                handleLiveTick(action);
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/next-round".equals(path)) {
                handleLiveNextRound();
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/restart".equals(path)) {
                handleLiveRestart();
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/pause".equals(path)) {
                handleLivePauseToggle();
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            if ("POST".equals(method) && "/api/game/publish".equals(path)) {
                handleLivePublish();
                sendJson(ex, 200, toLiveGameJson());
                return;
            }
            sendJson(ex, 404, "{\"error\":\"Невідомий ігровий маршрут\"}");
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        } catch (TransitionRejectedException | IllegalStateException e) {
            sendJson(ex, 409, "{\"error\":\"" + escapeJson(e.getMessage()) + "\",\"snapshot\":" + toLiveGameJson() + "}");
        }
    }

    private void initLiveGame(String levelKey) {
        this.currentLevelKey = "training".equalsIgnoreCase(levelKey) ? "training" : "citadel";
        Level level = "training".equals(currentLevelKey)
                ? Level.createTrainingLevel()
                : Level.createCitadelLevel();
        this.liveSession = new GameSession(level);
        this.liveSession.start();
        log.append(LIVE_SESSION_KEY, "NEW(" + currentLevelKey + ") + T1 start()", liveSession.getState().name());
    }

    private void handleLiveTick(CommandType action) {
        if (liveSession.getState() != SessionState.Simulating) {
            return;
        }
        liveSession.submitPlayerCommand(action);
        liveSession.advanceTick();
        if (liveSession.isGoalReached()) {
            liveSession.finishRound();
            log.append(LIVE_SESSION_KEY, "T7 finishRound() [ціль]", liveSession.getState().name());
            liveSession.complete();
            log.append(LIVE_SESSION_KEY, "T9 complete()", liveSession.getState().name());
        } else if (liveSession.getState() == SessionState.LimitReached) {
            log.append(LIVE_SESSION_KEY, "T2 advanceTick() [ліміт тактів]", liveSession.getState().name());
        }
    }

    private void handleLiveNextRound() {
        SessionState st = liveSession.getState();
        if (st == SessionState.Simulating) {
            liveSession.finishRoundEarly();
            log.append(LIVE_SESSION_KEY, "T7b finishRoundEarly()", liveSession.getState().name());
        } else if (st == SessionState.LimitReached) {
            liveSession.finishRound();
            log.append(LIVE_SESSION_KEY, "T7 finishRound()", liveSession.getState().name());
        }
        if (liveSession.getState() == SessionState.RoundFinished) {
            if (!liveSession.isGoalReached() && liveSession.getRoundNumber() <= liveSession.getLevel().getCloneLimit()) {
                liveSession.prepareNextRound();
                log.append(LIVE_SESSION_KEY, "T8 prepareNextRound() [Клон #"
                        + liveSession.getClones().size() + "]", liveSession.getState().name());
                liveSession.start();
                log.append(LIVE_SESSION_KEY, "T1 start() [Раунд " + liveSession.getRoundNumber() + "]",
                        liveSession.getState().name());
            } else if (!liveSession.isGoalReached()) {
                liveSession.fail();
                log.append(LIVE_SESSION_KEY, "T10 fail() [ліміт клонів]", liveSession.getState().name());
            }
        }
    }

    private void handleLiveRestart() {
        SessionState st = liveSession.getState();
        if (st == SessionState.Simulating || st == SessionState.LimitReached || st == SessionState.Paused) {
            liveSession.restartRound();
            log.append(LIVE_SESSION_KEY, "T5/T6 restartRound() [перезапис]", liveSession.getState().name());
            liveSession.start();
            log.append(LIVE_SESSION_KEY, "T1 start() [Раунд " + liveSession.getRoundNumber() + "]",
                    liveSession.getState().name());
        }
    }

    private void handleLivePauseToggle() {
        SessionState st = liveSession.getState();
        if (st == SessionState.Simulating || st == SessionState.LimitReached) {
            liveSession.pause();
            log.append(LIVE_SESSION_KEY, "T3 pause() [H=" + liveSession.getHistoryState() + "]",
                    liveSession.getState().name());
        } else if (st == SessionState.Paused) {
            liveSession.resume();
            log.append(LIVE_SESSION_KEY, "T4 resume() -> [H]", liveSession.getState().name());
        }
    }

    private void handleLivePublish() {
        Playthrough pt = liveSession.getPlaythrough();
        if (pt == null) {
            throw new IllegalStateException("Проходження ще не завершено");
        }
        UserAccount author = new UserAccount("student-ipz235", "Гравець (ІПЗ-23-5)", UserRole.RegisteredPlayer);
        author.signIn("session-token-demo");
        boolean published = pt.publish(author);
        log.append(LIVE_SESSION_KEY, "UC8 publish() [replay SHA-256]",
                published ? "Published" : "Rejected");
    }

    private void handleSession(HttpExchange ex) throws IOException {
        String[] parts = ex.getRequestURI().getPath().split("/");
        if (parts.length < 3 || parts[2].isBlank()) {
            sendJson(ex, 404, "{\"error\":\"Сеанс не вказано\"}");
            return;
        }
        String id = parts[2];
        String method = ex.getRequestMethod();

        if ("GET".equals(method) && parts.length == 3) {
            GameSession existing = sessions.get(id);
            if (existing == null) {
                sendJson(ex, 404, "{\"error\":\"Сеанс не знайдено\"}");
                return;
            }
            sendJson(ex, 200, toSessionJson(id, existing));
            return;
        }

        GameSession session = sessions.computeIfAbsent(id, k -> new GameSession(demoLevel()));
        if ("POST".equals(method) && parts.length == 3) {
            sendJson(ex, 201, toSessionJson(id, session));
            return;
        }

        if ("POST".equals(method) && parts.length == 5 && "COMMAND".equals(parts[3])) {
            try {
                CommandType action = CommandType.valueOf(parts[4]);
                session.submitPlayerCommand(action);
                log.append(id, "COMMAND:" + action.name(), session.getState().name());
                sendJson(ex, 200, toSessionJson(id, session));
            } catch (IllegalArgumentException e) {
                sendJson(ex, 400, "{\"error\":\"Невідома команда: " + parts[4] + "\"}");
            } catch (IllegalStateException e) {
                sendJson(ex, 409, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
            return;
        }

        if ("POST".equals(method) && parts.length == 4) {
            try {
                SessionEvent event = SessionEvent.valueOf(parts[3]);
                session.fire(event);
                log.append(id, event.name(), session.getState().name());
                sendJson(ex, 200, toSessionJson(id, session));
            } catch (IllegalArgumentException e) {
                sendJson(ex, 400, "{\"error\":\"Невідома подія: " + parts[3] + "\"}");
            } catch (TransitionRejectedException | IllegalStateException e) {
                sendJson(ex, 409, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
            return;
        }

        sendJson(ex, 405, "{\"error\":\"Непідтримуваний метод або маршрут\"}");
    }

    private String toLiveGameJson() {
        GameSession s = this.liveSession;
        Level lvl = s.getLevel();
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"levelKey\":\"").append(currentLevelKey).append("\",");
        sb.append("\"state\":\"").append(s.getState()).append("\",");
        sb.append("\"status\":\"").append(s.getStatus()).append("\",");
        sb.append("\"historyState\":\"").append(s.getHistoryState() == null ? "" : s.getHistoryState()).append("\",");
        sb.append("\"currentTick\":").append(s.getCurrentTick()).append(',');
        sb.append("\"roundTickLimit\":").append(lvl.getRoundTickLimit()).append(',');
        sb.append("\"roundNumber\":").append(s.getRoundNumber()).append(',');
        sb.append("\"cloneLimit\":").append(lvl.getCloneLimit()).append(',');
        sb.append("\"goalReached\":").append(s.isGoalReached()).append(',');
        sb.append("\"switchActive\":").append(s.isSwitchActive()).append(',');
        sb.append("\"width\":").append(lvl.getWidth()).append(',');
        sb.append("\"height\":").append(lvl.getHeight()).append(',');
        sb.append("\"activeCommandCount\":")
                .append(s.getActiveRecording() == null ? 0 : s.getActiveRecording().getCommandCount()).append(',');

        sb.append("\"player\":{")
                .append("\"x\":").append(s.getPlayer().getX()).append(',')
                .append("\"y\":").append(s.getPlayer().getY()).append(',')
                .append("\"inputEnabled\":").append(s.getPlayer().isInputEnabled())
                .append("},");

        sb.append("\"clones\":[");
        List<Clone> clones = s.getClones();
        for (int i = 0; i < clones.size(); i++) {
            Clone c = clones.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(c.getEntityId()).append(',')
                    .append("\"roundNumber\":").append(c.getRoundNumber()).append(',')
                    .append("\"x\":").append(c.getX()).append(',')
                    .append("\"y\":").append(c.getY()).append(',')
                    .append("\"currentTick\":").append(c.getCurrentTick()).append(',')
                    .append("\"durationTicks\":").append(c.getDurationTicks()).append(',')
                    .append("\"commandCount\":").append(c.getReplayedRecording().getCommandCount()).append(',')
                    .append("\"finished\":").append(c.isTimerCompleted()).append(',')
                    .append("\"lastAction\":\"").append(c.getLastAction() == null ? "Idle" : c.getLastAction()).append('"')
                    .append('}');
        }
        sb.append("],");

        sb.append("\"grid\":[");
        for (int y = lvl.getHeight() - 1; y >= 0; y--) {
            if (y < lvl.getHeight() - 1) sb.append(',');
            sb.append('[');
            for (int x = 0; x < lvl.getWidth(); x++) {
                if (x > 0) sb.append(',');
                sb.append('"').append(lvl.getTile(x, y)).append('"');
            }
            sb.append(']');
        }
        sb.append("],");

        Playthrough pt = s.getPlaythrough();
        if (pt != null) {
            sb.append("\"playthrough\":{")
                    .append("\"checksum\":\"").append(pt.getFinalChecksum()).append("\",")
                    .append("\"status\":\"").append(pt.getStatus()).append("\",")
                    .append("\"recordingsCount\":").append(pt.getRecordings().size())
                    .append("},");
        } else {
            sb.append("\"playthrough\":null,");
        }

        List<String> events = log.history(LIVE_SESSION_KEY);
        sb.append("\"history\":[");
        int start = Math.max(0, events.size() - 14);
        for (int i = start; i < events.size(); i++) {
            if (i > start) sb.append(',');
            sb.append('"').append(escapeJson(events.get(i))).append('"');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static Level demoLevel() {
        Level level = new Level(3, 1);
        level.placeTile(0, 0, "START");
        level.placeTile(2, 0, "GOAL");
        return level;
    }

    private String toSessionJson(String id, GameSession session) {
        return "{\"id\":\"" + escapeJson(id)
                + "\",\"state\":\"" + session.getState()
                + "\",\"status\":\"" + session.getStatus()
                + "\",\"currentTick\":" + session.getCurrentTick()
                + ",\"roundNumber\":" + session.getRoundNumber()
                + ",\"goalReached\":" + session.isGoalReached()
                + ",\"history\":\"" + escapeJson(String.join("; ", log.history(id))) + "\"}";
    }

    private static String queryParam(String rawQuery, String key, String defaultValue) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return defaultValue;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equals(key)) {
                return pair.substring(eq + 1);
            }
        }
        return defaultValue;
    }

    private static String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void sendJson(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
