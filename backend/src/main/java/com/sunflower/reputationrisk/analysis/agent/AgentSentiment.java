package com.sunflower.reputationrisk.analysis.agent;

import java.util.Set;

/** Frozen V1 sentiment codes used by the analysis contract. */
public enum AgentSentiment {
    POSITIVE,
    NEUTRAL,
    NEGATIVE,
    MIXED,
    UNKNOWN;

    public static final Set<String> CODES = Set.of(POSITIVE.name(), NEUTRAL.name(), NEGATIVE.name(), MIXED.name(), UNKNOWN.name());
}
