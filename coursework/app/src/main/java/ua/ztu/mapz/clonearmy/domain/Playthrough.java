package ua.ztu.mapz.clonearmy.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Завершене проходження рівня для детермінованого повтору, публікації та модерації.
 */
public class Playthrough implements Verifiable {
    private final UUID playthroughId;
    private final int levelVersion;
    private final String finalChecksum;
    private final Level completedLevel;
    private final List<Recording> recordings;
    private PublicationStatus status;
    private Instant publishedAt;
    private UserAccount author;
    private UUID sourceSessionId;

    Playthrough(Level completedLevel, List<Recording> recordings, String finalChecksum) {
        this.completedLevel = Objects.requireNonNull(completedLevel, "Рівень не може бути null");
        Objects.requireNonNull(recordings, "Список записів не може бути null");
        if (recordings.isEmpty()) {
            throw new IllegalArgumentException("Завершене проходження має містити щонайменше один запис");
        }
        this.playthroughId = UUID.randomUUID();
        List<Recording> copied = new ArrayList<>(recordings.size());
        for (Recording rec : recordings) {
            if (!rec.isClosed()) {
                throw new IllegalStateException("Усі записи проходження мають бути закриті");
            }
            rec.bindToPlaythrough(this.playthroughId);
            copied.add(rec);
        }
        this.recordings = Collections.unmodifiableList(copied);
        this.levelVersion = completedLevel.getVersion();
        this.finalChecksum = Objects.requireNonNull(finalChecksum, "Контрольна сума не може бути null");
        this.status = PublicationStatus.Local;
    }

    /**
     * Детерміновано відтворює фінальний раунд проходження на заданому рівні та повертає контрольну суму (UC5, UC6).
     */
    public String replay(Level level) {
        Objects.requireNonNull(level, "Рівень для повтору не може бути null");
        if (level.getVersion() != this.levelVersion) {
            throw new IllegalArgumentException("Невідповідність версії рівня для відтворення: очікувалась "
                    + this.levelVersion + ", отримано " + level.getVersion());
        }
        int startX = level.getStartX();
        int startY = level.getStartY();
        PlayerCharacter simPlayer = new PlayerCharacter(0, startX, startY);
        List<Clone> simClones = new ArrayList<>();
        for (int i = 0; i < recordings.size() - 1; i++) {
            simClones.add(new Clone(i + 1, i + 1, recordings.get(i), startX, startY));
        }
        Recording finalRoundRec = recordings.get(recordings.size() - 1);
        boolean goalReached = level.isGoal(simPlayer.getX(), simPlayer.getY());

        if (level.isPhysicsEnabled()) {
            List<SimulationEntity> allEntities = new ArrayList<>();
            allEntities.add(simPlayer);
            allEntities.addAll(simClones);

            for (int tick = 1; tick <= level.getRoundTickLimit() && !goalReached; tick++) {
                boolean switchActive = GameSession.isAnyEntityOnSwitch(level, simPlayer, simClones);
                for (Clone clone : simClones) {
                    clone.stepOnLevel(tick, level, allEntities, switchActive);
                }
                List<TimedCommand> cmds = finalRoundRec.commandsAt(tick);
                CommandType playerAction = cmds.isEmpty() ? CommandType.Idle : cmds.get(cmds.size() - 1).getAction();
                simPlayer.applyPhysicsStep(playerAction, level, simClones, switchActive);
                goalReached = level.isGoal(simPlayer.getX(), simPlayer.getY());
            }
        } else {
            for (int tick = 1; tick <= level.getRoundTickLimit() && !goalReached; tick++) {
                for (Clone clone : simClones) {
                    clone.step(tick);
                }
                for (TimedCommand cmd : finalRoundRec.commandsAt(tick)) {
                    simPlayer.applyCommand(cmd);
                }
                goalReached = level.isGoal(simPlayer.getX(), simPlayer.getY());
            }
        }
        return ChecksumSupport.computePlaythroughChecksum(
                level, recordings, simPlayer.getX(), simPlayer.getY(), goalReached);
    }

    /**
     * Виконує верифікацію детермінованості та публікує проходження або відхиляє його (UC8).
     */
    public boolean publish(UserAccount author) {
        Objects.requireNonNull(author, "Автор публікації не може бути null");
        if (!author.isSignedIn()) {
            throw new IllegalStateException("Користувач має виконати вхід перед публікацією");
        }
        String replayedChecksum = replay(completedLevel);
        if (verifyChecksum(replayedChecksum)) {
            this.author = author;
            this.status = PublicationStatus.Published;
            this.publishedAt = Instant.now();
            author.registerPublishedPlaythrough(this);
            return true;
        }
        this.status = PublicationStatus.Rejected;
        return false;
    }

    /** Приховує опубліковане проходження за запитом модератора (UC10). */
    public void hide(UserAccount moderator) {
        Objects.requireNonNull(moderator, "Модератор не може бути null");
        if (!moderator.canModerate()) {
            throw new SecurityException("Користувач не має прав адміністратора для модерації");
        }
        if (status != PublicationStatus.Published) {
            throw new IllegalStateException("Приховати можна лише опубліковане проходження, поточний статус: " + status);
        }
        this.status = PublicationStatus.Hidden;
    }

    void bindToSession(UUID sessionId) {
        if (this.sourceSessionId != null && !this.sourceSessionId.equals(sessionId)) {
            throw new IllegalStateException("Проходження вже належить іншому сеансу");
        }
        this.sourceSessionId = sessionId;
    }

    @Override
    public String computeChecksum() {
        return finalChecksum;
    }

    @Override
    public boolean verifyChecksum(String expected) {
        return finalChecksum.equals(expected);
    }

    public UUID getPlaythroughId() {
        return playthroughId;
    }

    public int getLevelVersion() {
        return levelVersion;
    }

    public String getFinalChecksum() {
        return finalChecksum;
    }

    public PublicationStatus getStatus() {
        return status;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Level getCompletedLevel() {
        return completedLevel;
    }

    public List<Recording> getRecordings() {
        return recordings;
    }

    public UserAccount getAuthor() {
        return author;
    }
}
