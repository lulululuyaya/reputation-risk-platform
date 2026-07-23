package com.sunflower.reputationrisk.analysis.integration;

import com.sunflower.reputationrisk.analysis.agent.AgentContentType;
import com.sunflower.reputationrisk.analysis.agent.AgentSentiment;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Local enforcement for the persisted schema in schemas/content-analysis-v1.schema.json. */
final class ContentAnalysisSchemaValidator {
    private static final Set<String> FIELDS = Set.of(
            "isRelevant", "sentimentCode", "stanceCode", "contentTypeCode", "primaryBusinessCategoryCode",
            "issueCode", "coreAppeal", "riskTypeCodes", "currentRiskLevel", "potentialRiskLevel",
            "needHandling", "confidence", "evidence");
    private static final Set<String> STANCES = Set.of("SUPPORT", "OPPOSE", "NEUTRAL", "UNKNOWN");
    private static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL", "UNCLASSIFIED");

    private ContentAnalysisSchemaValidator() {
    }

    static void validate(Map<String, Object> value) {
        if (!value.keySet().equals(FIELDS)
                || !(value.get("isRelevant") instanceof Boolean)
                || !(value.get("needHandling") instanceof Boolean)
                || !(value.get("confidence") instanceof Number confidence)
                || confidence.doubleValue() < 0 || confidence.doubleValue() > 1
                || !AgentSentiment.CODES.contains(value.get("sentimentCode"))
                || !AgentContentType.CODES.contains(value.get("contentTypeCode"))
                || !STANCES.contains(value.get("stanceCode"))
                || !RISK_LEVELS.contains(value.get("currentRiskLevel"))
                || !RISK_LEVELS.contains(value.get("potentialRiskLevel"))
                || !(value.get("riskTypeCodes") instanceof List<?> riskTypes)
                || !(value.get("evidence") instanceof List<?>)) {
            throw new IllegalArgumentException("Persisted content analysis does not satisfy content-analysis-v1 JSON Schema");
        }
        if (riskTypes.stream().anyMatch(type -> !(type instanceof String) || ((String) type).isBlank())
                || riskTypes.stream().distinct().count() != riskTypes.size()) {
            throw new IllegalArgumentException("riskTypeCodes must be unique nonblank strings");
        }
        nullableText(value.get("primaryBusinessCategoryCode"), "primaryBusinessCategoryCode");
        nullableText(value.get("issueCode"), "issueCode");
        nullableText(value.get("coreAppeal"), "coreAppeal");
    }

    private static void nullableText(Object value, String field) {
        if (value != null && (!(value instanceof String text) || text.isBlank())) {
            throw new IllegalArgumentException(field + " must be a nonblank string or null");
        }
    }
}
