package ua.ztu.mapz.clonearmy.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Тести 2D-фізики рівня, індивідуальних таймерів клонів і кооперативного проходження.
 */
class PuzzlePhysicsAndCloneTimerTest {

    @Test
    @DisplayName("Повне 3-раундове проходження «Цитаделі клонів»: міст із Клона #1, перемикач Клона #2 і SHA-256")
    void citadelFullThreeRoundSolutionAndDeterministicReplay() {
        Level citadel = Level.createCitadelLevel();
        GameSession session = new GameSession(citadel);

        // Раунд 1: рух до (5, 1), де Клон #1 служитиме опорою під високим виступом
        session.start();
        for (int i = 0; i < 4; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        assertEquals(5, session.getPlayer().getX());
        assertEquals(1, session.getPlayer().getY());
        Recording rec1 = session.finishRoundEarly();
        assertEquals(4, rec1.getDurationTicks());
        session.prepareNextRound();

        // Раунд 2: застрибуємо на Клона #1 (5, 2), потім на виступ (6, 4) і стаємо на перемикач B (7, 4)
        session.start();
        for (int i = 0; i < 4; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        // Чекаємо 1 такт, щоб Клон #1 зайняв позицію (5, 1), поки гравець на (4, 1) — за цей час повернувся крок назад
        session.submitPlayerCommand(CommandType.MoveLeft);
        session.advanceTick();
        assertEquals(4, session.getPlayer().getX());
        assertEquals(5, session.getClones().get(0).getX());
        assertTrue(session.getClones().get(0).hasFinished());

        // Стрибок на Клона #1: (4,1) -> Jump -> MoveRight -> Idle -> (5,2)
        session.submitPlayerCommand(CommandType.Jump);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.Idle);
        session.advanceTick();
        assertEquals(5, session.getPlayer().getX());
        assertEquals(2, session.getPlayer().getY());

        // Стрибок із голови Клона #1 на виступ (6,4): Jump -> MoveRight -> MoveRight на B(7,4)
        session.submitPlayerCommand(CommandType.Jump);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertEquals(6, session.getPlayer().getX());
        assertEquals(4, session.getPlayer().getY());

        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertEquals(7, session.getPlayer().getX());
        assertEquals(4, session.getPlayer().getY());
        assertTrue(session.isSwitchActive());

        Recording rec2 = session.finishRoundEarly();
        assertEquals(11, rec2.getDurationTicks());
        session.prepareNextRound();

        // Раунд 3: чекаємо, поки Клон #2 дійде до перемикача B (11 тактів), і проходимо крізь двері D до фінішу G(14,1)
        session.start();
        for (int i = 0; i < 11; i++) {
            session.submitPlayerCommand(CommandType.Idle);
            session.advanceTick();
        }
        assertTrue(session.isSwitchActive());
        assertTrue(session.getClones().get(0).hasFinished());
        assertTrue(session.getClones().get(1).hasFinished());

        for (int i = 0; i < 13; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        assertEquals(14, session.getPlayer().getX());
        assertEquals(1, session.getPlayer().getY());
        assertTrue(session.isGoalReached());

        session.finishRound();
        Playthrough pt = session.complete();
        assertEquals(3, pt.getRecordings().size());
        assertTrue(pt.verifyChecksum(pt.replay(citadel)));

        UserAccount author = new UserAccount("sub-citadel", "Максим", UserRole.RegisteredPlayer);
        author.signIn("token-ok");
        assertTrue(pt.publish(author));
        assertEquals(PublicationStatus.Published, pt.getStatus());
    }

    @Test
    @DisplayName("Зачинені двері блокують рух і відкриваються лише коли клон утримує перемикач")
    void closedDoorBlocksAndCloneSwitchOpensDoor() {
        Level training = Level.createTrainingLevel();
        GameSession session = new GameSession(training);
        session.start();

        // Ідемо вправо до зачинених дверей на x = 10 (9 кроків вправо від x=1)
        for (int i = 0; i < 12; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        assertFalse(session.isSwitchActive());
        assertEquals(9, session.getPlayer().getX());
        assertFalse(session.isGoalReached());

        // Перезаписуємо раунд: ставимо Клона #1 на перемикач B(5, 1)
        session.restartRound();
        session.start();
        for (int i = 0; i < 4; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        assertEquals(5, session.getPlayer().getX());
        assertTrue(session.isSwitchActive());
        session.finishRoundEarly();
        session.prepareNextRound();

        // Раунд 2: Клон #1 має індивідуальний таймер 4 такти, активує перемикач, і гравець проходить до G(12, 1)
        session.start();
        Clone clone1 = session.getClones().get(0);
        assertEquals(4, clone1.getDurationTicks());
        assertEquals(0, clone1.getCurrentTick());

        for (int i = 0; i < 4; i++) {
            session.submitPlayerCommand(CommandType.Idle);
            session.advanceTick();
        }
        assertEquals(4, clone1.getCurrentTick());
        assertEquals(0, clone1.getRemainingTicks());
        assertTrue(clone1.hasFinished());
        assertTrue(session.isSwitchActive());

        for (int i = 0; i < 11; i++) {
            session.submitPlayerCommand(CommandType.MoveRight);
            session.advanceTick();
        }
        assertEquals(12, session.getPlayer().getX());
        assertTrue(session.isGoalReached());
        // Переконуємося, що таймер клона залишився на 4, хоча таймер раунду дійшов до 15
        assertEquals(4, clone1.getCurrentTick());
        assertEquals(15, session.getCurrentTick());
    }

    @Test
    @DisplayName("Гравітація повертає персонажа на платформу після стрибка")
    void gravityReturnsPlayerToFloorAfterJump() {
        Level training = Level.createTrainingLevel();
        GameSession session = new GameSession(training);
        session.start();

        assertEquals(1, session.getPlayer().getY());
        session.submitPlayerCommand(CommandType.Jump);
        session.advanceTick();
        assertEquals(2, session.getPlayer().getY());

        session.submitPlayerCommand(CommandType.Idle);
        session.advanceTick();
        assertEquals(3, session.getPlayer().getY());

        session.submitPlayerCommand(CommandType.Idle);
        session.advanceTick();
        assertEquals(2, session.getPlayer().getY());

        session.submitPlayerCommand(CommandType.Idle);
        session.advanceTick();
        assertEquals(1, session.getPlayer().getY());
    }
}
