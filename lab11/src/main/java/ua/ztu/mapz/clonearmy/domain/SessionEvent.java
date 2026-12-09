package ua.ztu.mapz.clonearmy.domain;

/** Події машини станів GameSession відповідно до матриці Лаб. 10. */
public enum SessionEvent {
    START("start()"),
    ADVANCE_TICK("advanceTick()"),
    PAUSE("pause()"),
    RESUME("resume()"),
    RESTART_ROUND("restartRound()"),
    FINISH_ROUND("finishRound()"),
    PREPARE_NEXT_ROUND("prepareNextRound()"),
    COMPLETE("complete()"),
    FAIL("fail()");

    private final String signature;

    SessionEvent(String signature) {
        this.signature = signature;
    }

    public String getSignature() {
        return signature;
    }
}
