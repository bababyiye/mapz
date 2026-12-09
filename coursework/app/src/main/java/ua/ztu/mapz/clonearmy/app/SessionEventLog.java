package ua.ztu.mapz.clonearmy.app;

import java.util.List;

/** Інтерфейс журналу подій ігрових сеансів (Лаб. 11). */
public interface SessionEventLog {
    void append(String sessionId, String event, String newState);

    List<String> history(String sessionId);
}
