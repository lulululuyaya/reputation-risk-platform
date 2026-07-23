package com.sunflower.reputationrisk.event.aggregation;

import java.time.LocalDateTime;

record EventAggregationContent(
        long contentId, String title, String body, String sourceUrl, String platformCode, String businessCategory,
        String issueCode, String relevanceCode, String currentRiskLevel, String potentialRiskLevel, String coreAppeal,
        double confidence, long engagement, long followerCount, LocalDateTime publishedAt, String dataVersion
) {
    boolean relevant() { return "RELEVANT".equals(relevanceCode); }
    boolean emptyText() { return blank(title) && blank(body); }
    String comparableText() { return (nullToEmpty(title) + " " + nullToEmpty(body) + " " + nullToEmpty(coreAppeal)).trim(); }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static String nullToEmpty(String value) { return value == null ? "" : value; }
}
