package com.sunflower.reputationrisk.analysis.agent;

import java.util.Set;

/** Frozen V1 content codes used by the analysis contract. */
public enum AgentContentType {
    USER_POST,
    NEWS_REPORT,
    COMPLAINT_RECORD,
    QUESTION_ANSWER,
    GENERAL_DISCUSSION,
    MARKETING_PROMOTION,
    OFFICIAL_RESPONSE,
    UNKNOWN;

    public static final Set<String> CODES = Set.of(
            USER_POST.name(), NEWS_REPORT.name(), COMPLAINT_RECORD.name(), QUESTION_ANSWER.name(),
            GENERAL_DISCUSSION.name(), MARKETING_PROMOTION.name(), OFFICIAL_RESPONSE.name(), UNKNOWN.name());
}
