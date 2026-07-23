package com.sunflower.reputationrisk.routing;

import java.math.BigDecimal;
import java.util.Set;
import java.util.TreeSet;

/** Upstream contributes standard codes and observations only; no free-form department is accepted. */
public record EventRoutingInput(
        String eventCode, String issueCode, RoutingRiskLevel currentRiskLevel, RoutingRiskLevel potentialRiskLevel,
        Set<String> sensitiveTags, boolean crossPlatform, boolean mediaInvolved, boolean kolInvolved,
        BigDecimal confidence, boolean analysisFallback
) {
    public EventRoutingInput {
        if (blank(eventCode)) throw new IllegalArgumentException("eventCode is required");
        sensitiveTags = Set.copyOf(new TreeSet<>(sensitiveTags == null ? Set.of() : sensitiveTags));
        if (confidence != null && (confidence.signum() < 0 || confidence.compareTo(BigDecimal.ONE) > 0)) throw new IllegalArgumentException("confidence must be between zero and one");
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
}
