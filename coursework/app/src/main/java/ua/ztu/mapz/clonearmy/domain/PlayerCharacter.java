package ua.ztu.mapz.clonearmy.domain;

import java.util.List;
import java.util.Objects;

/**
 * Персонаж, яким керує гравець у поточному раунді.
 */
public class PlayerCharacter extends SimulationEntity {
    private CommandType pendingAction;
    private int lastInputTick = -1;
    private boolean inputEnabled;

    PlayerCharacter(int entityId, int startX, int startY) {
        super(entityId, startX, startY);
        this.inputEnabled = false;
    }

    /** Зчитує команду керування на вказаному такті, якщо ввід дозволено. */
    public TimedCommand readInput(CommandType action, int tick) {
        Objects.requireNonNull(action, "Дія керування не може бути null");
        if (!inputEnabled) {
            throw new IllegalStateException("Введення команд гравця вимкнено поза станом Running");
        }
        if (tick < 0) {
            throw new IllegalArgumentException("Номер такту має бути невідʼємним: " + tick);
        }
        this.pendingAction = action;
        this.lastInputTick = tick;
        return new TimedCommand(tick, 0, action);
    }

    @Override
    public void step(int tick) {
        if (pendingAction != null && lastInputTick == tick) {
            applyCommand(new TimedCommand(tick, 0, pendingAction));
            pendingAction = null;
        }
    }

    void stepOnLevel(int tick, Level level, List<? extends SimulationEntity> supportEntities, boolean switchActive) {
        CommandType action = (pendingAction != null && lastInputTick == tick) ? pendingAction : CommandType.Idle;
        pendingAction = null;
        applyPhysicsStep(action, level, supportEntities, switchActive);
    }

    @Override
    public void resetTo(int startX, int startY) {
        super.resetTo(startX, startY);
        this.pendingAction = null;
        this.lastInputTick = -1;
    }

    void setInputEnabled(boolean inputEnabled) {
        this.inputEnabled = inputEnabled;
    }

    public boolean isInputEnabled() {
        return inputEnabled;
    }

    public CommandType getPendingAction() {
        return pendingAction;
    }

    public int getLastInputTick() {
        return lastInputTick;
    }
}
