package ua.ztu.mapz.clonearmy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Обліковий запис користувача з роллю та перевірками прав доступу (Лаб. 2).
 */
public class UserAccount {
    private final UUID userId;
    private final String externalSubjectId;
    private final String displayName;
    private final UserRole role;
    private final List<Level> designedLevels = new ArrayList<>();
    private final List<Playthrough> publishedPlaythroughs = new ArrayList<>();
    private boolean signedIn;

    public UserAccount(String externalSubjectId, String displayName, UserRole role) {
        if (externalSubjectId == null || externalSubjectId.isBlank()) {
            throw new IllegalArgumentException("Зовнішній ідентифікатор не може бути порожнім");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Імʼя користувача не може бути порожнім");
        }
        this.userId = UUID.randomUUID();
        this.externalSubjectId = externalSubjectId;
        this.displayName = displayName;
        this.role = Objects.requireNonNull(role, "Роль користувача не може бути null");
    }

    /** Виконує вхід за токеном зовнішнього сервісу автентифікації (UC7). */
    public boolean signIn(String token) {
        if (token == null || token.isBlank()) {
            this.signedIn = false;
            return false;
        }
        this.signedIn = true;
        return true;
    }

    /** Перевіряє право редагування рівнів (UC9). */
    public boolean canEditLevels() {
        return role == UserRole.LevelDesigner || role == UserRole.Administrator;
    }

    /** Перевіряє право модерації опублікованих проходжень (UC10). */
    public boolean canModerate() {
        return role == UserRole.Administrator;
    }

    void registerDesignedLevel(Level level) {
        if (!designedLevels.contains(level)) {
            designedLevels.add(level);
        }
    }

    void registerPublishedPlaythrough(Playthrough playthrough) {
        if (!publishedPlaythroughs.contains(playthrough)) {
            publishedPlaythroughs.add(playthrough);
        }
    }

    public UUID getUserId() {
        return userId;
    }

    public String getExternalSubjectId() {
        return externalSubjectId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isSignedIn() {
        return signedIn;
    }

    public List<Level> getDesignedLevels() {
        return Collections.unmodifiableList(designedLevels);
    }

    public List<Playthrough> getPublishedPlaythroughs() {
        return Collections.unmodifiableList(publishedPlaythroughs);
    }
}
