package com.sunflower.reputationrisk.event.adjustment;

public class EventAdjustmentException extends RuntimeException {
    public enum Kind { FORBIDDEN, NOT_FOUND, CONFLICT }
    private final Kind kind;
    public EventAdjustmentException(Kind kind, String message) { super(message); this.kind = kind; }
    public Kind kind() { return kind; }
}
