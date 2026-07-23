package com.sunflower.reputationrisk.event.api;

import java.time.OffsetDateTime;

public record EventQueryRequest(
        int pageNo, int pageSize, String keyword, String status, String currentRiskLevel, String potentialRiskLevel,
        String businessCategoryCode, String platformCode, OffsetDateTime publishedFrom, OffsetDateTime publishedTo,
        String sentimentScope, String sortBy, String sortDirection
) { }
