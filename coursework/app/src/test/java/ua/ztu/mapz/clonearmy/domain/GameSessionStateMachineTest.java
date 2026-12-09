package ua.ztu.mapz.clonearmy.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ua.ztu.mapz.clonearmy.domain.SessionEvent.*;
import static ua.ztu.mapz.clonearmy.domain.SessionState.*;

/**
 * Автоматизовані тести машини станів GameSession за Лаб. 5 і Лаб. 10:
 * усі 23 тест-кейси ТК-01–ТК-23 та всі 50 прихованих шляхів таблиці «стан × подія».
 */
class GameSessionStateMachineTest {

    /** Лічильник викликів дій entry та exit складених і простих станів. */
    static class RecordingStateListener implements SessionStateListener {
        int enterReady;
        int enterRunning;
        int exitRunning;

        @Override
        public void onEnterReady(GameSession session) {
            enterReady++;
        }

        @Override
        public void onEnterRunning(GameSession session) {
            enterRunning++;
        }

        @Override
        public void onExitRunning(GameSession session) {
            exitRunning++;
        }
    }

    private static final Map<SessionState, Set<SessionEvent>> ALLOWED_EVENTS = Map.of(
            Ready, EnumSet.of(START),
            Simulating, EnumSet.of(ADVANCE_TICK, PAUSE, RESTART_ROUND, FINISH_ROUND),
            LimitReached, EnumSet.of(PAUSE, RESTART_ROUND, FINISH_ROUND),
            Paused, EnumSet.of(RESUME, RESTART_ROUND),
            RoundFinished, EnumSet.of(PREPARE_NEXT_ROUND, COMPLETE, FAIL),
            Completed, EnumSet.noneOf(SessionEvent.class),
            Failed, EnumSet.noneOf(SessionEvent.class)
    );

    private GameSession newSession(int roundTickLimit, int cloneLimit, int goalX) {
        Level level = new Level(roundTickLimit, cloneLimit);
        level.placeTile(0, 0, "START");
        level.placeTile(goalX, 0, "GOAL");
        return new GameSession(level);
    }

    private void reachGoalInTwoTicks(GameSession session) {
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertFalse(session.isGoalReached());
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertTrue(session.isGoalReached());
    }

    private void reachGoalInOneTick(GameSession session) {
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertTrue(session.isGoalReached());
    }

    private GameSession driveTo(SessionState targetState, RecordingStateListener listener) {
        GameSession session = newSession(3, 1, 2);
        if (listener != null) {
            session.setListener(listener);
        }
        switch (targetState) {
            case Ready -> { }
            case Simulating -> session.start();
            case LimitReached -> {
                session.start();
                session.advanceTick();
                session.advanceTick();
                session.advanceTick();
            }
            case Paused -> {
                session.start();
                session.advanceTick();
                session.pause();
            }
            case RoundFinished -> {
                session.start();
                session.advanceTick();
                session.advanceTick();
                session.advanceTick();
                session.finishRound();
            }
            case Completed -> {
                session.start();
                reachGoalInTwoTicks(session);
                session.finishRound();
                session.complete();
            }
            case Failed -> {
                GameSession failSession = newSession(3, 0, 2);
                if (listener != null) {
                    failSession.setListener(listener);
                }
                failSession.start();
                failSession.advanceTick();
                failSession.advanceTick();
                failSession.advanceTick();
                failSession.finishRound();
                failSession.fail();
                return failSession;
            }
        }
        return session;
    }

    @Test
    @DisplayName("ТК-01 Пряме проходження першого раунду з досягненням цілі")
    void tk01_directWinInFirstRound() {
        RecordingStateListener listener = new RecordingStateListener();
        GameSession session = newSession(3, 1, 2);
        session.setListener(listener);

        assertEquals(Ready, session.getState());
        session.start();
        assertEquals(Simulating, session.getState());
        assertTrue(session.getPlayer().isInputEnabled());

        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertEquals(1, session.getCurrentTick());
        assertFalse(session.isGoalReached());

        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertEquals(2, session.getCurrentTick());
        assertTrue(session.isGoalReached());

        Recording rec = session.finishRound();
        assertEquals(RoundFinished, session.getState());
        assertTrue(rec.isClosed());
        assertFalse(session.getPlayer().isInputEnabled());

        Playthrough pt = session.complete();
        assertEquals(Completed, session.getState());
        assertEquals(SessionStatus.Completed, session.getStatus());
        assertNotNull(pt);
        assertEquals(1, listener.enterRunning);
        assertEquals(1, listener.exitRunning);
    }

    @Test
    @DisplayName("ТК-02 Проходження другого раунду з клоном після вичерпання часу")
    void tk02_secondRoundWinWithCloneAfterTimeLimit() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        assertEquals(LimitReached, session.getState());

        session.finishRound();
        assertEquals(RoundFinished, session.getState());

        session.prepareNextRound();
        assertEquals(Ready, session.getState());
        assertEquals(2, session.getRoundNumber());
        assertEquals(1, session.getClones().size());

        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.finishRound();
        Playthrough pt = session.complete();

        assertEquals(Completed, session.getState());
        assertEquals(2, pt.getRecordings().size());
        assertTrue(pt.getRecordings().stream().allMatch(Recording::isClosed));
    }

    @Test
    @DisplayName("ТК-03 Пауза та відновлення через історію [H] у підстані Simulating")
    void tk03_pauseAndResumeHistoryInSimulating() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        assertEquals(1, session.getCurrentTick());

        session.pause();
        assertEquals(Paused, session.getState());
        assertFalse(session.getPlayer().isInputEnabled());

        session.resume();
        assertEquals(Simulating, session.getState());
        assertEquals(1, session.getCurrentTick());
        assertTrue(session.getPlayer().isInputEnabled());

        session.submitPlayerCommand(CommandType.MoveRight);
        session.advanceTick();
        session.finishRound();
        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-04 Пауза та відновлення через історію [H] у підстані LimitReached")
    void tk04_pauseAndResumeHistoryInLimitReached() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        assertEquals(LimitReached, session.getState());

        session.pause();
        assertEquals(Paused, session.getState());
        assertEquals(LimitReached, session.getHistoryState());

        session.resume();
        assertEquals(LimitReached, session.getState());
        assertEquals(3, session.getCurrentTick());
        assertTrue(session.getPlayer().isInputEnabled());

        session.finishRound();
        session.prepareNextRound();
        session.start();
        reachGoalInTwoTicks(session);
        session.finishRound();
        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-05 Перезапуск раунду з підстану Simulating і подальша перемога")
    void tk05_restartFromSimulatingAndWin() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        assertNotNull(session.getActiveRecording());

        session.restartRound();
        assertEquals(Ready, session.getState());
        assertEquals(0, session.getCurrentTick());
        assertEquals(1, session.getRoundNumber());
        assertFalse(session.getPlayer().isInputEnabled());
        assertNull(session.getActiveRecording());
        assertEquals(0, session.getRecordings().size());

        session.start();
        reachGoalInTwoTicks(session);
        session.finishRound();
        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-06 Перезапуск раунду з підстану LimitReached без зміни номера раунду")
    void tk06_restartFromLimitReachedKeepsRoundNumber() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        assertEquals(LimitReached, session.getState());

        session.restartRound();
        assertEquals(Ready, session.getState());
        assertEquals(0, session.getCurrentTick());
        assertEquals(1, session.getRoundNumber());
        assertTrue(session.getClones().isEmpty());

        session.start();
        reachGoalInTwoTicks(session);
        session.finishRound();
        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-07 Перезапуск раунду зі стану Paused (після Simulating)")
    void tk07_restartFromPausedAfterSimulating() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.pause();
        assertEquals(Paused, session.getState());

        session.restartRound();
        assertEquals(Ready, session.getState());
        assertEquals(1, session.getRoundNumber());
        assertNull(session.getActiveRecording());
        assertEquals(0, session.getRecordings().size());

        session.start();
        reachGoalInTwoTicks(session);
        session.finishRound();
        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-08 Перезапуск зі стану Paused (після LimitReached) і скидання історії [H]")
    void tk08_restartFromPausedAfterLimitReachedResetsHistory() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        assertEquals(LimitReached, session.getState());
        session.pause();
        assertEquals(LimitReached, session.getHistoryState());

        session.restartRound();
        assertEquals(Ready, session.getState());
        assertEquals(0, session.getCurrentTick());
        assertNull(session.getHistoryState());

        session.start();
        assertEquals(Simulating, session.getState());
    }

    @Test
    @DisplayName("ТК-09 Поразка у першому раунді за нульового ліміту клонів")
    void tk09_failInFirstRoundWhenCloneLimitZero() {
        GameSession session = newSession(3, 0, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        assertFalse(session.isGoalReached());
        session.finishRound();

        session.fail();
        assertEquals(Failed, session.getState());
        assertEquals(SessionStatus.Failed, session.getStatus());
        assertNull(session.getPlaythrough());
    }

    @Test
    @DisplayName("ТК-10 Поразка після вичерпання дозволеної кількості клонів")
    void tk10_failAfterExhaustingCloneLimit() {
        GameSession session = newSession(3, 1, 2);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        session.prepareNextRound();
        assertEquals(2, session.getRoundNumber());
        assertEquals(1, session.getClones().size());

        session.start();
        session.advanceTick();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        session.fail();

        assertEquals(Failed, session.getState());
        assertEquals(2, session.getRecordings().size());
    }

    @Test
    @DisplayName("ТК-11 Досягнення цілі на останньому такті та пріоритет перемоги")
    void tk11_goalOnLastTickGivesPriorityToComplete() {
        GameSession session = newSession(3, 0, 1);
        session.start();
        session.advanceTick();
        session.advanceTick();
        assertEquals(Simulating, session.getState());
        assertFalse(session.isGoalReached());

        reachGoalInOneTick(session);
        assertEquals(3, session.getCurrentTick());
        assertEquals(LimitReached, session.getState());
        assertTrue(session.isGoalReached());

        session.finishRound();
        assertEquals(RoundFinished, session.getState());
        assertThrows(TransitionRejectedException.class, session::fail);

        session.complete();
        assertEquals(Completed, session.getState());
    }

    @Test
    @DisplayName("ТК-12 Граничне значення тактів: на 1 менше за поріг LimitReached")
    void tk12_tickBoundaryOneBelowLimitReached() {
        GameSession session = newSession(3, 1, 5);
        session.start();
        session.advanceTick();
        assertEquals(1, session.getCurrentTick());

        session.advanceTick();
        assertEquals(2, session.getCurrentTick());
        assertEquals(Simulating, session.getState());
    }

    @Test
    @DisplayName("ТК-13 Граничне значення тактів: рівно на порозі LimitReached")
    void tk13_tickBoundaryExactlyAtLimitReached() {
        GameSession session = newSession(3, 1, 5);
        session.start();
        session.advanceTick();
        session.advanceTick();
        assertEquals(2, session.getCurrentTick());

        session.advanceTick();
        assertEquals(3, session.getCurrentTick());
        assertEquals(LimitReached, session.getState());
    }

    @Test
    @DisplayName("ТК-14 Граничне значення тактів: перевищення порогу в LimitReached")
    void tk14_tickBoundaryExceededInLimitReached() {
        GameSession session = driveTo(LimitReached, null);
        assertEquals(3, session.getCurrentTick());

        assertThrows(TransitionRejectedException.class, session::advanceTick);
        assertEquals(3, session.getCurrentTick());
        assertEquals(LimitReached, session.getState());
    }

    @Test
    @DisplayName("ТК-15 Граничне значення клонів: на 1 менше від ліміту")
    void tk15_cloneBoundaryOneBelowLimit() {
        GameSession session = newSession(2, 2, 5);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();

        session.prepareNextRound();
        assertEquals(2, session.getRoundNumber());
        assertEquals(1, session.getClones().size());
        assertEquals(Ready, session.getState());
        assertEquals(0, session.getCurrentTick());
    }

    @Test
    @DisplayName("ТК-16 Граничне значення клонів: рівно на межі ліміту")
    void tk16_cloneBoundaryExactlyAtLimit() {
        GameSession session = newSession(2, 2, 5);
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        session.prepareNextRound();

        session.start();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        assertEquals(2, session.getRoundNumber());

        session.prepareNextRound();
        assertEquals(3, session.getRoundNumber());
        assertEquals(2, session.getClones().size());
        assertEquals(Ready, session.getState());
        assertEquals(0, session.getCurrentTick());
    }

    @Test
    @DisplayName("ТК-17 Граничне значення клонів: перевищення ліміту на 1")
    void tk17_cloneBoundaryExceededLeadsToFail() {
        GameSession session = newSession(2, 2, 5);
        for (int r = 1; r <= 2; r++) {
            session.start();
            session.advanceTick();
            session.advanceTick();
            session.finishRound();
            session.prepareNextRound();
        }
        session.start();
        session.advanceTick();
        session.advanceTick();
        session.finishRound();
        assertEquals(3, session.getRoundNumber());

        assertThrows(TransitionRejectedException.class, session::prepareNextRound);
        assertEquals(RoundFinished, session.getState());
        assertEquals(2, session.getClones().size());

        session.fail();
        assertEquals(Failed, session.getState());
    }

    @Test
    @DisplayName("ТК-18 Прихований шлях: завершення нерозпочатого раунду зі стану Ready")
    void tk18_sneakPathFinishRoundFromReady() {
        GameSession session = newSession(3, 1, 2);
        assertThrows(TransitionRejectedException.class, session::finishRound);
        assertEquals(Ready, session.getState());
        assertTrue(session.getRecordings().isEmpty());
    }

    @Test
    @DisplayName("ТК-19 Прихований шлях: просування такту у стані паузи Paused")
    void tk19_sneakPathAdvanceTickFromPaused() {
        GameSession session = driveTo(Paused, null);
        assertThrows(TransitionRejectedException.class, session::advanceTick);
        assertEquals(Paused, session.getState());
        assertEquals(1, session.getCurrentTick());
        assertFalse(session.getPlayer().isInputEnabled());
    }

    @Test
    @DisplayName("ТК-20 Прихований шлях: перезапуск після закриття запису у RoundFinished")
    void tk20_sneakPathRestartFromRoundFinished() {
        GameSession session = driveTo(RoundFinished, null);
        int closedCount = session.getRecordings().size();

        assertThrows(TransitionRejectedException.class, session::restartRound);
        assertEquals(RoundFinished, session.getState());
        assertEquals(closedCount, session.getRecordings().size());
    }

    @Test
    @DisplayName("ТК-21 Прихований шлях: повторний запуск завершеного сеансу Completed")
    void tk21_sneakPathStartFromCompleted() {
        GameSession session = driveTo(Completed, null);
        assertThrows(TransitionRejectedException.class, session::start);
        assertEquals(Completed, session.getState());
        assertFalse(session.getPlayer().isInputEnabled());
    }

    @Test
    @DisplayName("ТК-22 Прихований шлях: підготовка нового раунду зі стану Failed")
    void tk22_sneakPathPrepareNextRoundFromFailed() {
        GameSession session = driveTo(Failed, null);
        assertThrows(TransitionRejectedException.class, session::prepareNextRound);
        assertEquals(Failed, session.getState());
        assertTrue(session.getClones().isEmpty());
    }

    @Test
    @DisplayName("ТК-23 Ізольований внутрішній перехід просування такту в Simulating")
    void tk23_internalTransitionAdvanceTickDoesNotTriggerEntryExit() {
        RecordingStateListener listener = new RecordingStateListener();
        GameSession session = newSession(5, 1, 5);
        session.setListener(listener);
        session.start();
        int entersBefore = listener.enterRunning;
        int exitsBefore = listener.exitRunning;

        session.advanceTick();
        assertEquals(Simulating, session.getState());
        assertEquals(1, session.getCurrentTick());
        assertTrue(session.getPlayer().isInputEnabled());
        assertEquals(entersBefore, listener.enterRunning);
        assertEquals(exitsBefore, listener.exitRunning);
    }

    static Stream<Arguments> sneakPaths() {
        Stream.Builder<Arguments> builder = Stream.builder();
        for (SessionState state : SessionState.values()) {
            Set<SessionEvent> allowed = ALLOWED_EVENTS.getOrDefault(state, Set.of());
            for (SessionEvent event : SessionEvent.values()) {
                if (!allowed.contains(event)) {
                    builder.add(Arguments.of(state, event));
                }
            }
        }
        return builder.build();
    }

    @Test
    @DisplayName("Перевірка кількості прихованих шляхів таблиці «стан × подія» (63 − 13 = 50)")
    void sneakPathCountIs50() {
        assertEquals(50, sneakPaths().count());
    }

    @ParameterizedTest(name = "Прихований шлях: {1} у стані {0} відхиляється")
    @MethodSource("sneakPaths")
    void sneakPathIsRejectedWithoutStateOrEntryExitChange(SessionState state, SessionEvent event) {
        RecordingStateListener listener = new RecordingStateListener();
        GameSession session = driveTo(state, listener);

        int readyBefore = listener.enterReady;
        int enterRunningBefore = listener.enterRunning;
        int exitRunningBefore = listener.exitRunning;
        int tickBefore = session.getCurrentTick();
        int roundBefore = session.getRoundNumber();

        assertThrows(TransitionRejectedException.class, () -> session.fire(event));
        assertEquals(state, session.getState());
        assertEquals(tickBefore, session.getCurrentTick());
        assertEquals(roundBefore, session.getRoundNumber());
        assertEquals(readyBefore, listener.enterReady);
        assertEquals(enterRunningBefore, listener.enterRunning);
        assertEquals(exitRunningBefore, listener.exitRunning);
    }
}
