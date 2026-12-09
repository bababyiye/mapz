package ua.ztu.mapz.clonearmy.domain;

/** Спостерігач дій входу й виходу станів GameSession (Лаб. 5). */
public interface SessionStateListener {
    default void onEnterReady(GameSession session) {}

    default void onEnterRunning(GameSession session) {}

    default void onExitRunning(GameSession session) {}
}
