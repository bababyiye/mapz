package ua.ztu.mapz.clonearmy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Запис часових команд одного раунду (композиційно утримує TimedCommand).
 */
public class Recording {
    private final UUID recordingId;
    private final int roundNumber;
    private final List<TimedCommand> commands = new ArrayList<>();
    private boolean closed;
    private int durationTicks;
    private UUID ownerSessionId;
    private UUID ownerPlaythroughId;

    public Recording(int roundNumber) {
        if (roundNumber < 1) {
            throw new IllegalArgumentException("Номер раунду запису має бути ≥ 1: " + roundNumber);
        }
        this.recordingId = UUID.randomUUID();
        this.roundNumber = roundNumber;
        this.closed = false;
        this.durationTicks = 0;
    }

    /** Додає нову команду в запис; відхиляє модифікацію після закриття запису. */
    public void addCommand(int tick, CommandType action) {
        if (closed) {
            throw new IllegalStateException("Неможливо додати команду до закритого запису");
        }
        Objects.requireNonNull(action, "Дія команди не може бути null");
        if (tick < 0) {
            throw new IllegalArgumentException("Номер такту має бути ≥ 0: " + tick);
        }
        int order = (int) commands.stream().filter(cmd -> cmd.isExecutedAt(tick)).count();
        commands.add(new TimedCommand(tick, order, action));
    }

    /** Повертає команди, що виконуються на заданому такті, із використанням isExecutedAt(). */
    public List<TimedCommand> commandsAt(int tick) {
        List<TimedCommand> result = new ArrayList<>();
        for (TimedCommand command : commands) {
            if (command.isExecutedAt(tick)) {
                result.add(command);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Пакетне закриття запису з фіксацією фактичної тривалості в тактах. */
    void closeAtTick(int finalTick) {
        int maxCmdTick = commands.stream().mapToInt(TimedCommand::getTick).max().orElse(0);
        this.durationTicks = Math.max(finalTick, maxCmdTick);
        this.closed = true;
    }

    /** Пакетне закриття запису при завершенні раунду (T7: finishRound). */
    void close() {
        closeAtTick(0);
    }

    void bindToSession(UUID sessionId) {
        if (this.ownerSessionId != null && !this.ownerSessionId.equals(sessionId)) {
            throw new IllegalStateException("Запис уже належить іншому ігровому сеансу");
        }
        this.ownerSessionId = sessionId;
    }

    void bindToPlaythrough(UUID playthroughId) {
        if (this.ownerPlaythroughId != null && !this.ownerPlaythroughId.equals(playthroughId)) {
            throw new IllegalStateException("Запис уже привʼязано до іншого проходження");
        }
        this.ownerPlaythroughId = playthroughId;
    }

    UUID getOwnerSessionId() {
        return ownerSessionId;
    }

    public UUID getRecordingId() {
        return recordingId;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public boolean isClosed() {
        return closed;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public int getCommandCount() {
        return commands.size();
    }

    public List<TimedCommand> getCommands() {
        return Collections.unmodifiableList(commands);
    }
}
