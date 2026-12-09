package ua.ztu.mapz.clonearmy.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Тести доменних інваріантів, меж та сценаріїв Лаб. 7, Лаб. 8 і Лаб. 10.
 */
class DomainInvariantsTest {

    @Test
    @DisplayName("Інваріант Level.roundTickLimit: допустимі лише значення 1..3600")
    void levelRoundTickLimitBounds() {
        assertThrows(IllegalArgumentException.class, () -> new Level(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Level(3601, 1));

        Level minLevel = new Level(1, 0);
        Level maxLevel = new Level(3600, 10);
        assertEquals(1, minLevel.getRoundTickLimit());
        assertEquals(3600, maxLevel.getRoundTickLimit());
    }

    @Test
    @DisplayName("Інваріант Level.cloneLimit: допустимі лише значення 0..10")
    void levelCloneLimitBounds() {
        assertThrows(IllegalArgumentException.class, () -> new Level(10, -1));
        assertThrows(IllegalArgumentException.class, () -> new Level(10, 11));

        Level zeroClones = new Level(10, 0);
        Level tenClones = new Level(10, 10);
        assertEquals(0, zeroClones.getCloneLimit());
        assertEquals(10, tenClones.getCloneLimit());
    }

    @Test
    @DisplayName("Інваріанти TimedCommand і Recording: tick >= 0 та заборона запису після close()")
    void recordingClosedAndCommandTickNonNegative() {
        Recording recording = new Recording(1);
        assertThrows(IllegalArgumentException.class, () -> recording.addCommand(-1, CommandType.MoveRight));

        recording.addCommand(1, CommandType.MoveRight);
        recording.addCommand(1, CommandType.Jump);
        assertEquals(2, recording.commandsAt(1).size());
        assertTrue(recording.commandsAt(1).get(0).isExecutedAt(1));
        assertFalse(recording.commandsAt(1).get(0).isExecutedAt(2));

        recording.close();
        assertTrue(recording.isClosed());
        assertThrows(IllegalStateException.class, () -> recording.addCommand(2, CommandType.Interact));
    }

    @Test
    @DisplayName("Інʼєктивність і належність записів одному GameSession (усунення Р1/Р2 Лаб. 8)")
    void recordingsAndClonesBelongToSingleSession() {
        Level level = new Level(2, 2);
        level.placeTile(2, 0, "GOAL");

        GameSession sessionA = new GameSession(level);
        sessionA.start();
        sessionA.submitPlayerCommand(CommandType.MoveRight);
        sessionA.advanceTick();
        sessionA.advanceTick();
        Recording closedA = sessionA.finishRound();
        sessionA.prepareNextRound();

        assertEquals(1, sessionA.getClones().size());
        Clone cloneA = sessionA.getClones().get(0);
        assertTrue(sessionA.getRecordings().contains(cloneA.getReplayedRecording()));

        UUID otherSessionId = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> closedA.bindToSession(otherSessionId));

        sessionA.start();
        sessionA.submitPlayerCommand(CommandType.MoveRight);
        sessionA.advanceTick();
        sessionA.submitPlayerCommand(CommandType.MoveRight);
        sessionA.advanceTick();
        sessionA.finishRound();
        Playthrough pt = sessionA.complete();

        assertThrows(IllegalStateException.class,
                () -> new Playthrough(level, List.of(closedA), pt.getFinalChecksum()));
    }

    @Test
    @DisplayName("Детерміноване відтворення Playthrough.replay() і публікація Published (UC6, UC8)")
    void deterministicReplayAndPublishSuccess() {
        Level level = new Level(3, 1);
        level.placeTile(0, 0, "START");
        level.placeTile(2, 0, "GOAL");

        GameSession session = new GameSession(level);
        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        session.prepareNextRound();

        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.finishRound();
        Playthrough playthrough = session.complete();

        String replayed = playthrough.replay(level);
        assertTrue(playthrough.verifyChecksum(replayed));
        assertEquals(session.computeChecksum(), playthrough.computeChecksum());

        UserAccount player = new UserAccount("sub-101", "Максим", UserRole.RegisteredPlayer);
        assertTrue(player.signIn("jwt-demo-token"));
        assertTrue(playthrough.publish(player));
        assertEquals(PublicationStatus.Published, playthrough.getStatus());
        assertNotNull(playthrough.getPublishedAt());
    }

    @Test
    @DisplayName("Відхилення публікації у статус Rejected при розбіжності контрольної суми (Сценарій Б Лаб. 6)")
    void publishRejectsTamperedChecksum() {
        Level level = new Level(3, 0);
        level.placeTile(0, 0, "START");
        level.placeTile(1, 0, "GOAL");

        GameSession session = new GameSession(level);
        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        Recording closed = session.finishRound();
        session.complete();

        Playthrough forged = new Playthrough(level, List.of(createClosedCopy(closed)), "0000badchecksum");
        UserAccount player = new UserAccount("sub-102", "Олена", UserRole.RegisteredPlayer);
        player.signIn("valid-token");

        assertFalse(forged.publish(player));
        assertEquals(PublicationStatus.Rejected, forged.getStatus());
    }

    @Test
    @DisplayName("Ролі UserAccount і модерація Playthrough.hide() (UC9, UC10)")
    void userRolesAndModeration() {
        UserAccount player = new UserAccount("sub-1", "Гравець", UserRole.RegisteredPlayer);
        UserAccount designer = new UserAccount("sub-2", "Дизайнер", UserRole.LevelDesigner);
        UserAccount admin = new UserAccount("sub-3", "Адмін", UserRole.Administrator);

        assertFalse(player.canEditLevels());
        assertFalse(player.canModerate());
        assertTrue(designer.canEditLevels());
        assertFalse(designer.canModerate());
        assertTrue(admin.canEditLevels());
        assertTrue(admin.canModerate());

        Level level = new Level(UUID.randomUUID(), 1, 3, 0, designer);
        level.placeTile(1, 0, "GOAL");
        GameSession session = new GameSession(level, player);
        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.finishRound();
        Playthrough pt = session.complete();

        player.signIn("token-p");
        assertTrue(pt.publish(player));
        assertThrows(SecurityException.class, () -> pt.hide(designer));

        pt.hide(admin);
        assertEquals(PublicationStatus.Hidden, pt.getStatus());
    }

    @Test
    @DisplayName("Відтворення дій клоном Clone.step() та ознака завершення hasFinished()")
    void cloneReplaysCommandsDeterministically() {
        Level level = new Level(4, 1);
        level.placeTile(0, 0, "START");
        level.placeTile(5, 0, "GOAL");

        GameSession session = new GameSession(level);
        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.Jump);
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        session.prepareNextRound();

        Clone clone = session.getClones().get(0);
        assertFalse(clone.hasFinished());
        assertEquals(0, clone.getX());
        assertEquals(0, clone.getY());

        session.start();
        session.advanceTick();
        assertEquals(1, clone.getX());
        assertEquals(0, clone.getY());
        assertFalse(clone.hasFinished());

        session.advanceTick();
        assertEquals(1, clone.getX());
        assertEquals(1, clone.getY());
        assertTrue(clone.hasFinished());
    }

    private Recording createClosedCopy(Recording original) {
        Recording copy = new Recording(original.getRoundNumber());
        for (TimedCommand cmd : original.getCommands()) {
            copy.addCommand(cmd.getTick(), cmd.getAction());
        }
        copy.close();
        return copy;
    }
}
