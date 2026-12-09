package ua.ztu.mapz.clonearmy.domain;

/** Виняток при відхиленні переходу машини станів через невідповідний стан або хибну охоронну умову. */
public class TransitionRejectedException extends RuntimeException {
    private final SessionState currentState;
    private final SessionEvent event;

    public TransitionRejectedException(SessionState currentState, SessionEvent event, String reason) {
        super("Відхилено подію " + event.getSignature() + " у стані " + currentState + ": " + reason);
        this.currentState = currentState;
        this.event = event;
    }

    public SessionState getCurrentState() {
        return currentState;
    }

    public SessionEvent getEvent() {
        return event;
    }
}
