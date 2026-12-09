package ua.ztu.mapz.clonearmy.domain;

/** Конкретні стани розгорнутої машини станів GameSession (Лаб. 5, Лаб. 10). */
public enum SessionState {
    Ready(SessionStatus.Ready),
    Simulating(SessionStatus.Running),
    LimitReached(SessionStatus.Running),
    Paused(SessionStatus.Paused),
    RoundFinished(SessionStatus.RoundFinished),
    Completed(SessionStatus.Completed),
    Failed(SessionStatus.Failed);

    private final SessionStatus status;

    SessionState(SessionStatus status) {
        this.status = status;
    }

    public SessionStatus toSessionStatus() {
        return status;
    }
}
