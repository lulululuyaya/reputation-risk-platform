package com.sunflower.reputationrisk.event.risk.query;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.api.*;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Pure JSON-to-contract mapper. A corrupt persisted audit JSON is an internal data error, never a fabricated response. */
public final class EventRiskAssessmentResponseMapper {
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private final ObjectMapper json;

    public EventRiskAssessmentResponseMapper(ObjectMapper json) { this.json = json; }

    public EventRiskAssessmentResponse detail(EventRiskAssessment row, String eventId) {
        Parsed parsed = parse(row);
        EventRiskAssessmentSummaryResponse summary = summary(row, eventId, parsed);
        return new EventRiskAssessmentResponse(summary.assessmentId(), summary.eventId(), summary.assessmentKey(),
                summary.assessmentVersion(), summary.ruleVersion(), summary.assessmentTime(), summary.status(),
                summary.currentRisk(), summary.potentialRisk(), summary.trend(), summary.confidence(),
                summary.dataCompleteness(), row.getInputFingerprint(), row.getAnalysisSourceCode(),
                parsed.contributions(), parsed.evidence());
    }

    public EventRiskAssessmentSummaryResponse summary(EventRiskAssessment row, String eventId) {
        return summary(row, eventId, parse(row));
    }

    private EventRiskAssessmentSummaryResponse summary(EventRiskAssessment row, String eventId, Parsed parsed) {
        BigDecimal currentWeight = availableWeight(parsed.contributions(), "CURRENT");
        BigDecimal potentialWeight = availableWeight(parsed.contributions(), "POTENTIAL");
        return new EventRiskAssessmentSummaryResponse(requiredText(row.getPublicId(), "assessmentPublicId"), eventId, row.getAssessmentKey(),
                row.getAssessmentVersion(), row.getRuleVersion(), time(row.getAssessmentTime()), row.getAssessmentStatus(),
                new CurrentRiskAssessmentResponse(row.getCurrentRiskScore(), row.getCurrentRiskLevel(), currentWeight),
                new PotentialRiskAssessmentResponse(row.getPotentialRiskScore(), row.getPotentialRiskLevel(),
                        row.getEscalationProbability(), potentialWeight), parsed.trend(), row.getConfidence(),
                parsed.completeness());
    }

    private Parsed parse(EventRiskAssessment row) {
        try {
            JsonNode snapshot = requiredObject(read(row.getFeatureSnapshot(), "featureSnapshot"), "featureSnapshot");
            return new Parsed(completeness(row, snapshot), trend(row, snapshot), contributions(row.getFactorContributions()),
                    evidence(row.getEvidence()));
        } catch (EventRiskAssessmentMappingException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new EventRiskAssessmentMappingException("风险评估审计 JSON 无法解析", exception);
        }
    }

    private RiskDataCompletenessResponse completeness(EventRiskAssessment row, JsonNode snapshot) {
        JsonNode value = requiredObject(snapshot.path("completeness"), "featureSnapshot.completeness");
        return new RiskDataCompletenessResponse(requiredDecimal(row.getDataCompleteness(), "dataCompleteness"),
                decimal(value, "contentAnalysis"), decimal(value, "metrics"), decimal(value, "publisher"),
                decimal(value, "propagation"), decimal(value, "historicalSimilarity"));
    }

    private TrendAssessmentResponse trend(EventRiskAssessment row, JsonNode snapshot) {
        JsonNode values = snapshot.path("metricTimePoints");
        if (!values.isArray()) throw new EventRiskAssessmentMappingException("featureSnapshot.metricTimePoints must be an array");
        List<LocalDateTime> times = new ArrayList<>();
        for (JsonNode value : values) {
            String at = text(value, "at");
            if (at == null) throw new EventRiskAssessmentMappingException("metric time point is missing at");
            times.add(LocalDateTime.parse(at));
        }
        BigDecimal hours = times.size() < 2 ? null : BigDecimal.valueOf(Duration.between(times.getFirst(), times.getLast()).toSeconds())
                .divide(BigDecimal.valueOf(3600), 4, RoundingMode.HALF_UP);
        return new TrendAssessmentResponse(requiredText(row.getTrendDirection(), "trendDirection"), times.size(), hours);
    }

    private List<RiskFactorContributionResponse> contributions(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        JsonNode values = read(raw, "factorContributions");
        if (!values.isArray()) throw new EventRiskAssessmentMappingException("factorContributions must be an array");
        List<RiskFactorContributionResponse> result = new ArrayList<>();
        for (JsonNode value : values) result.add(new RiskFactorContributionResponse(requiredText(value, "factorCode"),
                requiredText(value, "dimension"), decimal(value, "configuredWeight"), bool(value, "available"),
                nullableDecimal(value, "normalizedWeight"), nullableDecimal(value, "rawScore"),
                nullableDecimal(value, "weightedScore"), requiredText(value, "source"), nullableText(value, "reason")));
        return List.copyOf(result);
    }

    private List<RiskEvidenceResponse> evidence(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        JsonNode values = read(raw, "evidence");
        if (!values.isArray()) throw new EventRiskAssessmentMappingException("evidence must be an array");
        List<RiskEvidenceResponse> result = new ArrayList<>();
        for (JsonNode value : values) {
            List<String> factors = new ArrayList<>(); JsonNode codes = value.path("factorCodes");
            if (!codes.isArray()) throw new EventRiskAssessmentMappingException("evidence.factorCodes must be an array");
            for (JsonNode code : codes) { if (!code.isTextual()) throw new EventRiskAssessmentMappingException("evidence.factorCodes must contain strings"); factors.add(code.asText()); }
            String observed = requiredText(value, "observedAt");
            result.add(new RiskEvidenceResponse(requiredText(value, "evidenceType"), requiredText(value, "referenceType"),
                    requiredText(value, "referenceId"), time(LocalDateTime.parse(observed)), factors,
                    requiredText(value, "description")));
        }
        return List.copyOf(result);
    }

    private BigDecimal availableWeight(List<RiskFactorContributionResponse> values, String dimension) {
        return values.stream().filter(value -> dimension.equals(value.dimension()) && value.available())
                .map(RiskFactorContributionResponse::configuredWeight).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    private JsonNode read(String raw, String field) { try { return json.readTree(raw); } catch (Exception exception) { throw new EventRiskAssessmentMappingException(field + " JSON 无法解析", exception); } }
    private JsonNode requiredObject(JsonNode value, String field) { if (value == null || !value.isObject()) throw new EventRiskAssessmentMappingException(field + " must be an object"); return value; }
    private BigDecimal decimal(JsonNode node, String field) { BigDecimal value = nullableDecimal(node, field); return requiredDecimal(value, field); }
    private BigDecimal nullableDecimal(JsonNode node, String field) { JsonNode value = node.path(field); if (value.isMissingNode() || value.isNull()) return null; if (!value.isNumber() && !value.isTextual()) throw new EventRiskAssessmentMappingException(field + " must be numeric or null"); try { return value.decimalValue(); } catch (Exception exception) { throw new EventRiskAssessmentMappingException(field + " is invalid", exception); } }
    private BigDecimal requiredDecimal(BigDecimal value, String field) { if (value == null) throw new EventRiskAssessmentMappingException(field + " is required"); return value; }
    private boolean bool(JsonNode node, String field) { JsonNode value = node.path(field); if (!value.isBoolean()) throw new EventRiskAssessmentMappingException(field + " must be boolean"); return value.asBoolean(); }
    private String text(JsonNode node, String field) { JsonNode value = node.path(field); return value.isTextual() ? value.asText() : null; }
    private String requiredText(JsonNode node, String field) { String value = text(node, field); return requiredText(value, field); }
    private String requiredText(String value, String field) { if (value == null || value.isBlank()) throw new EventRiskAssessmentMappingException(field + " is required"); return value; }
    private String nullableText(JsonNode node, String field) { JsonNode value = node.path(field); return value.isNull() || value.isMissingNode() ? null : requiredText(node, field); }
    private String time(LocalDateTime value) { return value == null ? null : value.atOffset(ZoneOffset.ofHours(8)).format(API_TIME); }
    private record Parsed(RiskDataCompletenessResponse completeness, TrendAssessmentResponse trend,
                          List<RiskFactorContributionResponse> contributions, List<RiskEvidenceResponse> evidence) { }
}
