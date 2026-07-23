package com.sunflower.reputationrisk.event.risk.api;

import java.util.List;

public record RiskEvidenceResponse(String evidenceType, String referenceType, String referenceId, String observedAt,
                                   List<String> factorCodes, String description) {
    public RiskEvidenceResponse { factorCodes = List.copyOf(factorCodes == null ? List.of() : factorCodes); }
}
