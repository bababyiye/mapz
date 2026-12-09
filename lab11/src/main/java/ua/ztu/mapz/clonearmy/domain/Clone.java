package ua.ztu.mapz.clonearmy.domain;

import java.util.List;
import java.util.Objects;

/**
 * Клон, що детерміновано відтворює записані команди попереднього раунду (Лаб. 2).
 */
public class Clone extends SimulationEntity {
    private final int roundNumber;
    private final Recording replayedRecording;
    private int nextCommandIndex;
    private boolean finished;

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
        this.nextCommandIndex = 0;
        this.finished = replayedRecording.getCommands().isEmpty();
    }

    @Override
    public void step(int tick) {
        List<TimedCommand> commands = replayedRecording.getCommands();
        while (nextCommandIndex < commands.size() && commands.get(nextCommandIndex).getTick() <= tick) {
            TimedCommand cmd = commands.get(nextCommandIndex);
            if (cmd.isExecutedAt(tick)) {
                applyCommand(cmd);
            }
            nextCommandIndex++;
        }
        if (nextCommandIndex >= commands.size()) {
            finished = true;
        }
    }

    @Override
    public void resetTo(int startX, int startY) {
        super.resetTo(startX, startY);
        this.nextCommandIndex = 0;
        this.finished = replayedRecording.getCommands().isEmpty();
    }

    public boolean hasFinished() {
        return finished;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public int getNextCommandIndex() {
        return nextCommandIndex;
    }

    public Recording getReplayedRecording() {
        return replayedRecording;
    }
}
