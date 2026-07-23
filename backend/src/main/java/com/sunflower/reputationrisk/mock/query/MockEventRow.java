package com.sunflower.reputationrisk.mock.query;

import java.time.LocalDateTime;

public record MockEventRow(Long id, String eventCode, String eventTitle, String eventSummary, String businessTopicCode,
                            String issueCode, String currentRiskLevel, String potentialRiskLevel, String priorityCode,
                            String statusCode, LocalDateTime eventStartAt, LocalDateTime eventEndAt) { }
