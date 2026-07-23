package com.sunflower.reputationrisk.event.risk.evaluation;

import java.util.Optional;

/** Strict evaluation-only severity order; unrecognized source values are reported as invalid. */
public enum RiskSeverity {
    LOW, MEDIUM, HIGH, CRITICAL;

    public static Optional<RiskSeverity> parse(String value) {
        if (value == null || value.isBlank()) return Optional.empty();
        try { return Optional.of(valueOf(value)); } catch (IllegalArgumentException exception) { return Optional.empty(); }
    }

    public static boolean isInvalid(String value) { return value != null && !value.isBlank() && parse(value).isEmpty(); }
    public boolean highOrCritical() { return this == HIGH || this == CRITICAL; }
}
