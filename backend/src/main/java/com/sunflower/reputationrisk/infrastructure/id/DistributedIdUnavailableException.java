package com.sunflower.reputationrisk.infrastructure.id;

/** Raised rather than risking a duplicated identifier when wall-clock time is unsafe. */
public class DistributedIdUnavailableException extends IllegalStateException {
    public DistributedIdUnavailableException(String message) { super(message); }
}
