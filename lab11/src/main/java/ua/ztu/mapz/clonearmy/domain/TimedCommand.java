package ua.ztu.mapz.clonearmy.domain;

import java.util.Objects;

/**
 * Детермінована команда керування з фіксованим тактом і порядком у межах такту (Лаб. 2).
 */
public final class TimedCommand {
    private final int tick;
    private final int order;
    private final CommandType action;

    TimedCommand(int tick, int order, CommandType action) {
        // Інваріант із Лаб. 8: tick >= 0
        if (tick < 0) {
            throw new IllegalArgumentException("Номер такту команди не може бути відʼємним: " + tick);
        }
        if (order < 0) {
            throw new IllegalArgumentException("Порядок команди в такті не може бути відʼємним: " + order);
        }
        this.tick = tick;
        this.order = order;
        this.action = Objects.requireNonNull(action, "Тип команди не може бути null");
    }

    public int getTick() {
        return tick;
    }

    public int getOrder() {
        return order;
    }

    public CommandType getAction() {
        return action;
    }

    /** Перевіряє, чи виконується команда на вказаному такті. */
    public boolean isExecutedAt(int tick) {
        return this.tick == tick;
    }
}
