package ua.ztu.mapz.clonearmy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Ігровий сеанс із детермінованою потактовою 2D-симуляцією, клонами та машиною станів.
 */
public class GameSession implements Verifiable {
    private final UUID sessionId;
    private final Level level;
    private final UserAccount initiator;
    private final PlayerCharacter player;
    private final List<Clone> clones = new ArrayList<>();
    private final List<Recording> recordings = new ArrayList<>();
    private final int startX;
    private final int startY;

    private SessionStatus status;
    private SessionState state;
    private SessionState historyState;
    private int currentTick;
    private int roundNumber;
    private boolean goalReached;
    private boolean switchActive;
    private Recording activeRecording;
    private Playthrough playthrough;
    private SessionStateListener listener;

    public GameSession(Level level) {
        this(level, null);
    }

    public GameSession(Level level, UserAccount initiator) {
        this.sessionId = UUID.randomUUID();
        this.level = Objects.requireNonNull(level, "Рівень сеансу не може бути null");
        this.initiator = initiator;
        this.startX = level.getStartX();
        this.startY = level.getStartY();
        this.player = new PlayerCharacter(0, startX, startY);
        this.roundNumber = 1;
        this.currentTick = 0;
        this.goalReached = false;
        this.switchActive = false;
        this.historyState = null;
        this.state = SessionState.Ready;
        this.status = SessionStatus.Ready;
    }

    /** Подає команду гравця на наступний такт симуляції в межах активного раунду. */
    public TimedCommand submitPlayerCommand(CommandType action) {
        if (state != SessionState.Simulating) {
            throw new IllegalStateException("Команду можна подати лише у підстані Simulating, поточний стан: " + state);
        }
        if (goalReached || currentTick >= level.getRoundTickLimit()) {
            throw new IllegalStateException("Раунд уже досяг цілі або ліміту тактів");
        }
        int targetTick = currentTick + 1;
        TimedCommand command = player.readInput(action, targetTick);
        if (action != CommandType.Idle) {
            activeRecording.addCommand(command.getTick(), command.getAction());
        }
        return command;
    }

    /** T1 start(): Ready -> Running (Simulating). */
    public void start() {
        if (state != SessionState.Ready) {
            throw new TransitionRejectedException(state, SessionEvent.START, "старт можливий лише зі стану Ready");
        }
        this.historyState = null;
        this.switchActive = false;
        Recording newRecording = new Recording(roundNumber);
        newRecording.bindToSession(sessionId);
        this.activeRecording = newRecording;
        enterRunning(SessionState.Simulating);
    }

    /**
     * I1 advanceTick(): Simulating -> Simulating [!goalReached && currentTick + 1 < roundTickLimit].
     * T2 advanceTick(): Simulating -> LimitReached [!goalReached && currentTick + 1 == roundTickLimit].
     */
    public void advanceTick() {
        if (state != SessionState.Simulating) {
            throw new TransitionRejectedException(state, SessionEvent.ADVANCE_TICK,
                    "подія дозволена лише у підстані Simulating");
        }
        if (goalReached) {
            throw new TransitionRejectedException(state, SessionEvent.ADVANCE_TICK, "ціль уже досягнуто");
        }
        if (currentTick >= level.getRoundTickLimit()) {
            throw new TransitionRejectedException(state, SessionEvent.ADVANCE_TICK, "досягнуто ліміт тактів");
        }

        int nextTick = currentTick + 1;
        if (level.isPhysicsEnabled()) {
            boolean switchBeforeStep = isAnyEntityOnSwitch(level, player, clones);
            List<SimulationEntity> allEntities = new ArrayList<>();
            allEntities.add(player);
            allEntities.addAll(clones);
            for (Clone clone : clones) {
                clone.stepOnLevel(nextTick, level, allEntities, switchBeforeStep);
            }
            player.stepOnLevel(nextTick, level, clones, switchBeforeStep);
            this.switchActive = isAnyEntityOnSwitch(level, player, clones);
        } else {
            for (Clone clone : clones) {
                clone.step(nextTick);
            }
            player.step(nextTick);
        }

        currentTick = nextTick;
        goalReached = level.isGoal(player.getX(), player.getY());

        if (nextTick < level.getRoundTickLimit()) {
            // I1: внутрішній перехід у Simulating без зміни стану й без виклику entry/exit
            return;
        }
        // T2: перехід у підстан LimitReached у межах складеного стану Running
        this.state = SessionState.LimitReached;
    }

    static boolean isAnyEntityOnSwitch(Level level, PlayerCharacter player, List<Clone> clones) {
        if (!level.hasSwitch()) {
            return false;
        }
        if (level.isSwitch(player.getX(), player.getY())) {
            return true;
        }
        for (Clone clone : clones) {
            if (level.isSwitch(clone.getX(), clone.getY())) {
                return true;
            }
        }
        return false;
    }

    /** T3 pause(): Running (Simulating | LimitReached) -> Paused; зберігає історію [H]. */
    public void pause() {
        if (state != SessionState.Simulating && state != SessionState.LimitReached) {
            throw new TransitionRejectedException(state, SessionEvent.PAUSE,
                    "призупинення можливе лише зі стану Running");
        }
        this.historyState = this.state;
        exitRunning();
        this.state = SessionState.Paused;
        this.status = SessionStatus.Paused;
    }

    /** T4 resume(): Paused -> [H] (Simulating або LimitReached). */
    public void resume() {
        if (state != SessionState.Paused) {
            throw new TransitionRejectedException(state, SessionEvent.RESUME,
                    "відновлення можливе лише зі стану Paused");
        }
        SessionState target = (this.historyState != null) ? this.historyState : SessionState.Simulating;
        this.historyState = null;
        enterRunning(target);
    }

    /** T5 / T6 restartRound(): Running | Paused -> Ready; відкидає незавершений запис і скидає [H]. */
    public void restartRound() {
        if (state != SessionState.Simulating && state != SessionState.LimitReached && state != SessionState.Paused) {
            throw new TransitionRejectedException(state, SessionEvent.RESTART_ROUND,
                    "перезапуск можливий лише зі станів Running або Paused");
        }
        if (state != SessionState.Paused) {
            exitRunning();
        }
        this.activeRecording = null;
        this.historyState = null;
        this.goalReached = false;
        this.switchActive = false;
        enterReady();
    }

    /** T7 finishRound(): Running -> RoundFinished [goalReached || currentTick == roundTickLimit]; закриває запис. */
    public Recording finishRound() {
        if (state != SessionState.Simulating && state != SessionState.LimitReached) {
            throw new TransitionRejectedException(state, SessionEvent.FINISH_ROUND,
                    "завершення раунду можливе лише зі стану Running");
        }
        if (!goalReached && currentTick != level.getRoundTickLimit()) {
            throw new TransitionRejectedException(state, SessionEvent.FINISH_ROUND,
                    "не досягнуто ні цілі, ні ліміту тактів roundTickLimit");
        }
        return closeActiveRecordingAndFinish();
    }

    /**
     * T7b finishRoundEarly(): дострокове завершення раунду гравцем для створення клона з точною тривалістю запису.
     */
    public Recording finishRoundEarly() {
        if (state != SessionState.Simulating && state != SessionState.LimitReached) {
            throw new TransitionRejectedException(state, SessionEvent.FINISH_ROUND,
                    "дострокове завершення раунду можливе лише зі стану Running");
        }
        return closeActiveRecordingAndFinish();
    }

    private Recording closeActiveRecordingAndFinish() {
        exitRunning();
        activeRecording.closeAtTick(currentTick);
        Recording closed = activeRecording;
        recordings.add(closed);
        activeRecording = null;
        this.state = SessionState.RoundFinished;
        this.status = SessionStatus.RoundFinished;
        return closed;
    }

    /** T8 prepareNextRound(): RoundFinished -> Ready [!goalReached && roundNumber <= cloneLimit]; створює клона. */
    public void prepareNextRound() {
        if (state != SessionState.RoundFinished) {
            throw new TransitionRejectedException(state, SessionEvent.PREPARE_NEXT_ROUND,
                    "підготовка наступного раунду можлива лише зі стану RoundFinished");
        }
        if (goalReached) {
            throw new TransitionRejectedException(state, SessionEvent.PREPARE_NEXT_ROUND,
                    "ціль уже досягнуто, слід виконати complete()");
        }
        if (roundNumber > level.getCloneLimit()) {
            throw new TransitionRejectedException(state, SessionEvent.PREPARE_NEXT_ROUND,
                    "перевищено ліміт клонів: roundNumber=" + roundNumber + " > cloneLimit=" + level.getCloneLimit());
        }
        Recording sourceRecording = recordings.get(roundNumber - 1);
        if (!sessionId.equals(sourceRecording.getOwnerSessionId())) {
            throw new IllegalStateException("Запис раунду не належить поточному ігровому сеансу");
        }
        boolean alreadyReplayed = clones.stream().anyMatch(c -> c.getReplayedRecording() == sourceRecording);
        if (alreadyReplayed) {
            throw new IllegalStateException("Цей запис уже закріплено за іншим клоном");
        }
        Clone newClone = new Clone(clones.size() + 1, roundNumber, sourceRecording, startX, startY);
        clones.add(newClone);
        roundNumber++;
        this.switchActive = false;
        enterReady();
    }

    /** T9 complete(): RoundFinished -> Completed [goalReached]; формує Playthrough. */
    public Playthrough complete() {
        if (state != SessionState.RoundFinished) {
            throw new TransitionRejectedException(state, SessionEvent.COMPLETE,
                    "завершення рівня можливе лише зі стану RoundFinished");
        }
        if (!goalReached) {
            throw new TransitionRejectedException(state, SessionEvent.COMPLETE,
                    "ціль рівня не досягнуто");
        }
        for (Recording rec : recordings) {
            if (!sessionId.equals(rec.getOwnerSessionId())) {
                throw new IllegalStateException("Запис із іншого сеансу не може увійти до Playthrough");
            }
        }
        String checksum = computeChecksum();
        Playthrough created = new Playthrough(level, recordings, checksum);
        created.bindToSession(sessionId);
        this.playthrough = created;
        this.state = SessionState.Completed;
        this.status = SessionStatus.Completed;
        return created;
    }

    /** T10 fail(): RoundFinished -> Failed [!goalReached && roundNumber > cloneLimit]. */
    public void fail() {
        if (state != SessionState.RoundFinished) {
            throw new TransitionRejectedException(state, SessionEvent.FAIL,
                    "фіксація поразки можлива лише зі стану RoundFinished");
        }
        if (goalReached) {
            throw new TransitionRejectedException(state, SessionEvent.FAIL,
                    "ціль досягнуто, сеанс не може завершитися поразкою");
        }
        if (roundNumber <= level.getCloneLimit()) {
            throw new TransitionRejectedException(state, SessionEvent.FAIL,
                    "ще доступні клони: roundNumber=" + roundNumber + " <= cloneLimit=" + level.getCloneLimit());
        }
        this.state = SessionState.Failed;
        this.status = SessionStatus.Failed;
    }

    /** Диспетчеризує будь-яку подію таблиці «стан × подія» Лаб. 10. */
    public void fire(SessionEvent event) {
        Objects.requireNonNull(event, "Подія не може бути null");
        switch (event) {
            case START -> start();
            case ADVANCE_TICK -> advanceTick();
            case PAUSE -> pause();
            case RESUME -> resume();
            case RESTART_ROUND -> restartRound();
            case FINISH_ROUND -> finishRound();
            case PREPARE_NEXT_ROUND -> prepareNextRound();
            case COMPLETE -> complete();
            case FAIL -> fail();
        }
    }

    private void enterReady() {
        this.currentTick = 0;
        this.player.resetTo(startX, startY);
        for (Clone clone : clones) {
            clone.resetTo(startX, startY);
        }
        this.state = SessionState.Ready;
        this.status = SessionStatus.Ready;
        if (listener != null) {
            listener.onEnterReady(this);
        }
    }

    private void enterRunning(SessionState targetSubstate) {
        this.state = targetSubstate;
        this.status = SessionStatus.Running;
        this.player.setInputEnabled(true);
        if (listener != null) {
            listener.onEnterRunning(this);
        }
    }

    private void exitRunning() {
        this.player.setInputEnabled(false);
        if (listener != null) {
            listener.onExitRunning(this);
        }
    }

    @Override
    public String computeChecksum() {
        List<Recording> snapshot = new ArrayList<>(recordings);
        if (activeRecording != null) {
            snapshot.add(activeRecording);
        }
        return ChecksumSupport.computePlaythroughChecksum(
                level, snapshot, player.getX(), player.getY(), goalReached);
    }

    @Override
    public boolean verifyChecksum(String expected) {
        return computeChecksum().equals(expected);
    }

    public void setListener(SessionStateListener listener) {
        this.listener = listener;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public SessionState getState() {
        return state;
    }

    public SessionState getHistoryState() {
        return historyState;
    }

    public int getCurrentTick() {
        return currentTick;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public boolean isGoalReached() {
        return goalReached;
    }

    public boolean isSwitchActive() {
        return switchActive;
    }

    public Level getLevel() {
        return level;
    }

    public UserAccount getInitiator() {
        return initiator;
    }

    public PlayerCharacter getPlayer() {
        return player;
    }

    public List<Clone> getClones() {
        return Collections.unmodifiableList(clones);
    }

    public List<Recording> getRecordings() {
        return Collections.unmodifiableList(recordings);
    }

    public Recording getActiveRecording() {
        return activeRecording;
    }

    public Playthrough getPlaythrough() {
        return playthrough;
    }
}
