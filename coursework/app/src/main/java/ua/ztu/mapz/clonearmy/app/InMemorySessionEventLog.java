package ua.ztu.mapz.clonearmy.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Реалізація журналу подій у памʼяті для автономного запуску та тестів. */
public class InMemorySessionEventLog implements SessionEventLog {
    private final Map<String, List<String>> storage = new ConcurrentHashMap<>();

    @Override
    public void append(String sessionId, String event, String newState) {
        storage.computeIfAbsent(sessionId, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(event + " -> " + newState);
    }

    @Override
    public List<String> history(String sessionId) {
        return List.copyOf(storage.getOrDefault(sessionId, List.of()));
    }
}
