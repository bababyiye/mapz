package ua.ztu.mapz.clonearmy.domain;

import java.util.Objects;

/**
 * Абстрактна рухома сутність симуляції з цілочисельними координатами (Лаб. 2).
 */
public abstract class SimulationEntity {
    protected int entityId;
    protected int x;
    protected int y;

    protected SimulationEntity(int entityId, int startX, int startY) {
        this.entityId = entityId;
        this.x = startX;
        this.y = startY;
    }

    /** Детерміноване застосування часової команди до координат сутності. */
    public void applyCommand(TimedCommand command) {
        Objects.requireNonNull(command, "Команда не може бути null");
        switch (command.getAction()) {
            case MoveLeft -> x--;
            case MoveRight -> x++;
            case Jump -> y++;
            case Interact -> {
                // Взаємодія не змінює координати, але фіксується в команді запису
            }
        }
    }

    /** Скидання координат сутності до початкової позиції рівня. */
    public void resetTo(int startX, int startY) {
        this.x = startX;
        this.y = startY;
    }

    public abstract void step(int tick);

    public int getEntityId() {
        return entityId;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }
}
