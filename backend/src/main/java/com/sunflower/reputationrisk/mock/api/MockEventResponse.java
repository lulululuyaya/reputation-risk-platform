package com.sunflower.reputationrisk.mock.api;

import java.time.LocalDateTime;
import java.util.List;

public record MockEventResponse(Long id, String eventCode, String title, String summary, String businessTopic,
                                String issueCode, String currentRiskLevel, String potentialRiskLevel, String priority,
                                String status, LocalDateTime startAt, LocalDateTime endAt, long relatedOpinionCount,
                                long platformCount, boolean crossPlatform, boolean mediaInvolved,
                                long officialResponseCount, List<String> propagationStages) { }
