package ua.ztu.mapz.clonearmy.domain;

import java.util.List;
import java.util.Objects;

/**
 * Абстрактна рухома сутність симуляції з цілочисельними координатами та 2D-фізикою.
 */
public abstract class SimulationEntity {
    protected int entityId;
    protected int x;
    protected int y;
    protected int jumpTicksRemaining;

    protected SimulationEntity(int entityId, int startX, int startY) {
        this.entityId = entityId;
        this.x = startX;
        this.y = startY;
        this.jumpTicksRemaining = 0;
    }

    /** Детерміноване застосування часової команди без 2D-колізій (базовий режим моделі). */
    public void applyCommand(TimedCommand command) {
        Objects.requireNonNull(command, "Команда не може бути null");
        switch (command.getAction()) {
            case MoveLeft -> x--;
            case MoveRight -> x++;
            case Jump -> y++;
            case Interact, Idle -> {
                // Очікування та взаємодія не змінюють координати
            }
        }
    }

    /** Детермінований крок 2D-фізики з гравітацією, платформами, дверима та опорою на клонів. */
    void applyPhysicsStep(CommandType action, Level level,
                          List<? extends SimulationEntity> supportEntities, boolean switchActive) {
        boolean grounded = hasSupportBelow(level, supportEntities, switchActive);
        boolean roseThisTick = false;

        if (action == CommandType.Jump && grounded && jumpTicksRemaining == 0) {
            jumpTicksRemaining = 2;
        }

        if (jumpTicksRemaining > 0) {
            if (!level.isSolid(x, y + 1, switchActive) && y + 1 < level.getHeight()) {
                y++;
                roseThisTick = true;
            } else {
                jumpTicksRemaining = 0;
            }
            if (jumpTicksRemaining > 0) {
                jumpTicksRemaining--;
            }
        }

        if (action == CommandType.MoveLeft) {
            if (x - 1 >= 0 && !level.isSolid(x - 1, y, switchActive)) {
                x--;
            }
        } else if (action == CommandType.MoveRight) {
            if (x + 1 < level.getWidth() && !level.isSolid(x + 1, y, switchActive)) {
                x++;
            }
        }

        if (!roseThisTick && !hasSupportBelow(level, supportEntities, switchActive) && y > 0) {
            y--;
        }
    }

    private boolean hasSupportBelow(Level level, List<? extends SimulationEntity> supportEntities, boolean switchActive) {
        if (y <= 0) {
            return true;
        }
        if (level.isSolid(x, y - 1, switchActive)) {
            return true;
        }
        if (supportEntities != null) {
            for (SimulationEntity other : supportEntities) {
                if (other != this && other.getX() == x && other.getY() == y - 1) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Скидання координат і вертикального імпульсу сутності до початкової позиції рівня. */
    public void resetTo(int startX, int startY) {
        this.x = startX;
        this.y = startY;
        this.jumpTicksRemaining = 0;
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

    public int getJumpTicksRemaining() {
        return jumpTicksRemaining;
    }
}
