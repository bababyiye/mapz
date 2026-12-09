package ua.ztu.mapz.clonearmy.domain;

import java.util.List;
import java.util.Objects;

/**
 * Клон, що синхронно відтворює записані команди попереднього раунду з власним таймером прогресу.
 */
public class Clone extends SimulationEntity {
    private final int roundNumber;
    private final Recording replayedRecording;
    private final int durationTicks;
    private int currentTick;
    private int nextCommandIndex;
    private boolean finished;
    private CommandType lastAction;

    Clone(int entityId, int roundNumber, Recording replayedRecording, int startX, int startY) {
        super(entityId, startX, startY);
        if (roundNumber < 1) {
            throw new IllegalArgumentException("Номер раунду клона має бути ≥ 1: " + roundNumber);
        }
        this.replayedRecording = Objects.requireNonNull(replayedRecording, "Запис для відтворення не може бути null");
        if (!replayedRecording.isClosed()) {
            throw new IllegalStateException("Клон може відтворювати лише закритий запис раунду");
        }
        this.roundNumber = roundNumber;
        this.durationTicks = replayedRecording.getDurationTicks();
        this.currentTick = 0;
        this.nextCommandIndex = 0;
        this.finished = durationTicks == 0 && replayedRecording.getCommands().isEmpty();
    }

    @Override
    public void step(int tick) {
        List<TimedCommand> commands = replayedRecording.getCommands();
        this.currentTick = Math.min(tick, durationTicks);
        while (nextCommandIndex < commands.size() && commands.get(nextCommandIndex).getTick() <= tick) {
            TimedCommand cmd = commands.get(nextCommandIndex);
            if (cmd.isExecutedAt(tick)) {
                applyCommand(cmd);
                lastAction = cmd.getAction();
            }
            nextCommandIndex++;
        }
        if (nextCommandIndex >= commands.size()) {
            finished = true;
        }
    }

    void stepOnLevel(int tick, Level level, List<? extends SimulationEntity> supportEntities, boolean switchActive) {
        List<TimedCommand> commands = replayedRecording.getCommands();
        CommandType action = CommandType.Idle;
        if (tick <= durationTicks) {
            this.currentTick = tick;
            while (nextCommandIndex < commands.size() && commands.get(nextCommandIndex).getTick() <= tick) {
                TimedCommand cmd = commands.get(nextCommandIndex);
                if (cmd.isExecutedAt(tick)) {
                    action = cmd.getAction();
                }
                nextCommandIndex++;
            }
            this.lastAction = action;
            applyPhysicsStep(action, level, supportEntities, switchActive);
        } else {
            // Після вичерпання власного запису клон припиняє команди, але підпорядковується гравітації
            this.lastAction = CommandType.Idle;
            applyPhysicsStep(CommandType.Idle, level, supportEntities, switchActive);
        }
        if (nextCommandIndex >= commands.size()) {
            this.finished = true;
        }
    }

    @Override
    public void resetTo(int startX, int startY) {
        super.resetTo(startX, startY);
        this.currentTick = 0;
        this.nextCommandIndex = 0;
        this.lastAction = null;
        this.finished = replayedRecording.getCommands().isEmpty();
    }

    public boolean hasFinished() {
        return finished;
    }

    public boolean isTimerCompleted() {
        return currentTick >= durationTicks;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public int getNextCommandIndex() {
        return nextCommandIndex;
    }

    public int getCurrentTick() {
        return currentTick;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public int getRemainingTicks() {
        return Math.max(0, durationTicks - currentTick);
    }

    public CommandType getLastAction() {
        return lastAction;
    }

    public Recording getReplayedRecording() {
        return replayedRecording;
    }
}
