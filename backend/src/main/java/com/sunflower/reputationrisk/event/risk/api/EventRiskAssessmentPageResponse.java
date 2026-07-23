package com.sunflower.reputationrisk.event.risk.api;

import com.sunflower.reputationrisk.opinion.api.PageInfoResponse;
import java.util.List;

public record EventRiskAssessmentPageResponse(List<EventRiskAssessmentSummaryResponse> items, PageInfoResponse page) {
    public EventRiskAssessmentPageResponse { items = List.copyOf(items == null ? List.of() : items); }
}
