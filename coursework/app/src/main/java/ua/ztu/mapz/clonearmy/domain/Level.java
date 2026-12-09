package ua.ztu.mapz.clonearmy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Рівень гри з 2D-геометрією (платформи, перемикач, двері, фініш) та обмеженнями тактів і клонів.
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
    private int width = 16;
    private int height = 8;
    private boolean physicsEnabled;
    private int startX;
    private int startY;
    private int goalX = -1;
    private int goalY = -1;
    private int switchX = -1;
    private int switchY = -1;
    private boolean hasSwitch;

    public Level(int roundTickLimit, int cloneLimit) {
        this(UUID.randomUUID(), 1, roundTickLimit, cloneLimit, null);
    }

    public Level(UUID levelId, int version, int roundTickLimit, int cloneLimit, UserAccount designer) {
        this.levelId = Objects.requireNonNull(levelId, "Ідентифікатор рівня не може бути null");
        if (version < 1) {
            throw new IllegalArgumentException("Версія рівня має бути ≥ 1: " + version);
        }
        // Інваріанти з Лаб. 7: roundTickLimit ∈ 1..3600, cloneLimit ∈ 0..10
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

    /**
     * Створює основний 3-раундовий рівень-головоломку «Цитадель клонів»:
     * Клон #1 служить платформою під виступом, Клон #2 утримує перемикач, гравець проходить до порталу.
     */
    public static Level createCitadelLevel() {
        Level level = new Level(UUID.fromString("3f1c2a90-5b7e-4c1d-9a21-6d0e8f4b1a01"), 1, 180, 3, null);
        level.loadGrid(List.of(
                "################",
                "#..............#",
                "#..............#",
                "#......B.......#",
                "#.....####.....#",
                "#...........D..#",
                "#S..........D.G#",
                "################"
        ));
        return level;
    }

    /**
     * Створює навчальний 2-раундовий рівень «Тренувальний шлюз» із перемикачем і дверима.
     */
    public static Level createTrainingLevel() {
        Level level = new Level(UUID.fromString("4a2b3c81-1e9f-4a5b-8c32-7f1d9e2a4b02"), 1, 120, 2, null);
        level.loadGrid(List.of(
                "##############",
                "#............#",
                "#............#",
                "#.........D..#",
                "#S...B....D.G#",
                "##############"
        ));
        return level;
    }

    /** Завантажує 2D-карту рівня з рядків ASCII (згори донизу) та вмикає 2D-фізику зіткнень. */
    public void loadGrid(List<String> rows) {
        Objects.requireNonNull(rows, "Карта рівня не може бути null");
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Карта рівня не може бути порожньою");
        }
        this.height = rows.size();
        this.width = rows.get(0).length();
        this.tileGrid.clear();
        this.tiles.clear();
        this.hasSwitch = false;
        this.physicsEnabled = true;

        for (int rowIdx = 0; rowIdx < rows.size(); rowIdx++) {
            String row = rows.get(rowIdx);
            if (row.length() != width) {
                throw new IllegalArgumentException("Усі рядки карти мають бути однакової довжини");
            }
            int y = height - 1 - rowIdx;
            for (int x = 0; x < row.length(); x++) {
                char ch = row.charAt(x);
                placeTile(x, y, mapCharToTile(ch));
            }
        }
    }

    private static String mapCharToTile(char ch) {
        return switch (ch) {
            case '#' -> "WALL";
            case 'S' -> "START";
            case 'G' -> "GOAL";
            case 'B' -> "SWITCH";
            case 'D' -> "DOOR";
            default -> "EMPTY";
        };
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
        } else if ("G".equals(normalized) || "GOAL".equals(normalized)) {
            this.goalX = x;
            this.goalY = y;
        } else if ("B".equals(normalized) || "BUTTON".equals(normalized) || "SWITCH".equals(normalized)) {
            this.switchX = x;
            this.switchY = y;
            this.hasSwitch = true;
        }
        tiles.clear();
        for (Map.Entry<String, String> entry : tileGrid.entrySet()) {
            tiles.add(entry.getKey() + ":" + entry.getValue());
        }
    }

    public String getTile(int x, int y) {
        return tileGrid.getOrDefault(x + "," + y, "EMPTY");
    }

    /** Перевіряє, чи є клітинка твердою перешкодою з урахуванням стану перемикача дверей. */
    public boolean isSolid(int x, int y, boolean switchActive) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return true;
        }
        String tile = getTile(x, y);
        if ("#".equals(tile) || "WALL".equals(tile) || "PLATFORM".equals(tile)) {
            return true;
        }
        if ("D".equals(tile) || "DOOR".equals(tile) || "GATE".equals(tile)) {
            return !switchActive;
        }
        return false;
    }

    /** Перевіряє, чи розташований на позиції (x, y) перемикач дверей. */
    public boolean isSwitch(int x, int y) {
        String tile = getTile(x, y);
        return "B".equals(tile) || "BUTTON".equals(tile) || "SWITCH".equals(tile);
    }

    /** Перевіряє, чи розташований на позиції (x, y) цільовий тайл рівня. */
    public boolean isGoal(int x, int y) {
        String tile = tileGrid.get(x + "," + y);
        return "G".equals(tile) || "GOAL".equals(tile);
    }

    public void setPhysicsEnabled(boolean physicsEnabled) {
        this.physicsEnabled = physicsEnabled;
    }

    public boolean isPhysicsEnabled() {
        return physicsEnabled;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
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

    public int getGoalX() {
        return goalX;
    }

    public int getGoalY() {
        return goalY;
    }

    public int getSwitchX() {
        return switchX;
    }

    public int getSwitchY() {
        return switchY;
    }

    public boolean hasSwitch() {
        return hasSwitch;
    }
}
