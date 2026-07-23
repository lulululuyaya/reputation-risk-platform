package com.sunflower.reputationrisk.event.risk.fingerprint;

import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringPolicy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class RiskInputFingerprintCalculator {
    private final CanonicalRiskInputSerializer serializer;
    public RiskInputFingerprintCalculator() { this(new CanonicalRiskInputSerializer()); }
    public RiskInputFingerprintCalculator(EventRiskScoringPolicy policy) { this(new CanonicalRiskInputSerializer(policy)); }
    public RiskInputFingerprintCalculator(CanonicalRiskInputSerializer serializer) { this.serializer = serializer; }
    public String calculate(EventRiskAssessmentInput input) {
        try { byte[] digest = MessageDigest.getInstance("SHA-256").digest(serializer.serialize(input).getBytes(StandardCharsets.UTF_8)); return java.util.HexFormat.of().formatHex(digest); }
        catch (Exception exception) { throw new IllegalStateException("cannot calculate event-risk input fingerprint", exception); }
    }
    public String canonicalSnapshot(EventRiskAssessmentInput input) { return serializer.serialize(input); }
}
