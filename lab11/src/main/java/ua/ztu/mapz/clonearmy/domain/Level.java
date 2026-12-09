package ua.ztu.mapz.clonearmy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Рівень гри з картою тайлів, версією та формальними обмеженнями тактів і клонів (Лаб. 2, Лаб. 7).
 */
public class Level {
    public static final int MIN_TICK_LIMIT = 1;
    public static final int MAX_TICK_LIMIT = 3600;
    public static final int MIN_CLONE_LIMIT = 0;
    public static final int MAX_CLONE_LIMIT = 10;

    private final UUID levelId;
    private final int version;
    private final int roundTickLimit;
    private final int cloneLimit;
    private final Map<String, String> tileGrid = new TreeMap<>();
    private final List<String> tiles = new ArrayList<>();
    private final UserAccount designer;
    private int startX;
    private int startY;

    public Level(int roundTickLimit, int cloneLimit) {
        this(UUID.randomUUID(), 1, roundTickLimit, cloneLimit, null);
    }

    public Level(UUID levelId, int version, int roundTickLimit, int cloneLimit, UserAccount designer) {
        this.levelId = Objects.requireNonNull(levelId, "Ідентифікатор рівня не може бути null");
        if (version < 1) {
            throw new IllegalArgumentException("Версія рівня має бути ≥ 1: " + version);
        }
        // Інваріанти з Лаб. 7 (SimulationState): roundTickLimit ∈ 1..3600, cloneLimit ∈ 0..10
        if (roundTickLimit < MIN_TICK_LIMIT || roundTickLimit > MAX_TICK_LIMIT) {
            throw new IllegalArgumentException(
                    "roundTickLimit має бути в межах " + MIN_TICK_LIMIT + ".." + MAX_TICK_LIMIT + ": " + roundTickLimit);
        }
        if (cloneLimit < MIN_CLONE_LIMIT || cloneLimit > MAX_CLONE_LIMIT) {
            throw new IllegalArgumentException(
                    "cloneLimit має бути в межах " + MIN_CLONE_LIMIT + ".." + MAX_CLONE_LIMIT + ": " + cloneLimit);
        }
        this.version = version;
        this.roundTickLimit = roundTickLimit;
        this.cloneLimit = cloneLimit;
        this.designer = designer;
        if (designer != null) {
            designer.registerDesignedLevel(this);
        }
    }

    /** Розміщує тайл на карті рівня за цілочисельними координатами. */
    public void placeTile(int x, int y, String tile) {
        if (x < 0 || y < 0) {
            throw new IllegalArgumentException("Координати тайла не можуть бути відʼємними: (" + x + ", " + y + ")");
        }
        if (tile == null || tile.isBlank()) {
            throw new IllegalArgumentException("Тип тайла не може бути порожнім");
        }
        String normalized = tile.trim().toUpperCase();
        String key = x + "," + y;
        tileGrid.put(key, normalized);
        if ("S".equals(normalized) || "START".equals(normalized)) {
            this.startX = x;
            this.startY = y;
        }
        tiles.clear();
        for (Map.Entry<String, String> entry : tileGrid.entrySet()) {
            tiles.add(entry.getKey() + ":" + entry.getValue());
        }
    }

    /** Перевіряє, чи розташований на позиції (x, y) цільовий тайл рівня. */
    public boolean isGoal(int x, int y) {
        String tile = tileGrid.get(x + "," + y);
        return "G".equals(tile) || "GOAL".equals(tile);
    }

    public UUID getLevelId() {
        return levelId;
    }

    public int getVersion() {
        return version;
    }

    public List<String> getTiles() {
        return Collections.unmodifiableList(tiles);
    }

    public int getRoundTickLimit() {
        return roundTickLimit;
    }

    public int getCloneLimit() {
        return cloneLimit;
    }

    public UserAccount getDesigner() {
        return designer;
    }

    public int getStartX() {
        return startX;
    }

    public int getStartY() {
        return startY;
    }
}
