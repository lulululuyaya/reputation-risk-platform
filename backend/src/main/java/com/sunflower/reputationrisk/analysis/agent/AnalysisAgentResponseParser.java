package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Strict local parser for a provider's model text. It permits only raw JSON or one enclosing JSON
 * Markdown fence, then relies on the frozen Java contract and business validator.
 */
public class AnalysisAgentResponseParser {
    private static final Set<String> REQUIRED_ROOT_FIELDS = Set.of(
            "relevant", "contentType", "sentiment", "coreAppeal", "businessCategoryCandidate",
            "issueCodeCandidates", "semanticRiskSignals", "mediaInvolved", "regulatoryInvolved",
            "officialResponse", "manualReviewSuggested", "confidence", "evidence", "modelName",
            "modelVersion", "promptVersion", "analysisVersion", "fallbackReason");
    private static final Set<String> REQUIRED_SIGNAL_FIELDS = Set.of(
            "consumerRightsRisk", "legalRisk", "regulatoryRisk", "dataSecurityRisk", "fundSecurityRisk",
            "suspectedFraudRisk", "misleadingMarketingRisk", "collectionComplianceRisk", "evidenceReliability");
    private static final Set<String> REQUIRED_EVIDENCE_FIELDS = Set.of("evidenceType", "sourceType", "quote", "reason");

    private final ObjectMapper strictObjectMapper;
    private final AgentOutputValidator validator;

    public AnalysisAgentResponseParser(ObjectMapper objectMapper, AgentOutputValidator validator) {
        this.strictObjectMapper = Objects.requireNonNull(objectMapper, "objectMapper").copy()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true)
                .configure(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, true);
        this.validator = Objects.requireNonNull(validator, "validator");
    }

    public AnalysisAgentParseResult parse(AnalysisAgentRequest request, ModelResponse response) {
        if (response == null || response.content() == null || response.content().isBlank()) {
            return AnalysisAgentParseResult.failure(AgentExecutionFailureType.EMPTY_RESPONSE,
                    "model response did not contain analysis text");
        }

        String json = unwrapSingleJsonFence(response.content().trim());
        if (json == null || json.isBlank()) {
            return AnalysisAgentParseResult.failure(AgentExecutionFailureType.INVALID_JSON,
                    "model response is not a standalone JSON object");
        }
        if (!json.startsWith("{") || !json.endsWith("}")) {
            return AnalysisAgentParseResult.failure(AgentExecutionFailureType.INVALID_JSON,
                    "model response must contain only one JSON object");
        }

        try {
            JsonNode root = strictObjectMapper.readTree(json);
            String schemaProblem = validateSchemaShape(root);
            if (schemaProblem != null) {
                return AnalysisAgentParseResult.failure(AgentExecutionFailureType.SCHEMA_VALIDATION_FAILED, schemaProblem);
            }
            AnalysisAgentResult result = strictObjectMapper.treeToValue(root, AnalysisAgentResult.class);
            AgentValidationResult validation = validator.validate(request, result);
            if (!validation.isValid()) {
                return AnalysisAgentParseResult.failure(AgentExecutionFailureType.BUSINESS_VALIDATION_FAILED,
                        "model result failed local business validation: " + validationSummary(validation.errors()));
            }
            return AnalysisAgentParseResult.success(result);
        } catch (JsonProcessingException exception) {
            return AnalysisAgentParseResult.failure(AgentExecutionFailureType.INVALID_JSON,
                    "model response could not be parsed as JSON");
        }
    }

    private String validationSummary(List<AgentValidationError> errors) {
        return errors.stream().limit(6)
                .map(error -> error.code() + "@" + error.field())
                .reduce((left, right) -> left + "," + right).orElse("UNKNOWN");
    }

    private String unwrapSingleJsonFence(String candidate) {
        if (!candidate.startsWith("```")) {
            return candidate;
        }
        int lineEnd = candidate.indexOf('\n');
        if (lineEnd < 0) {
            return null;
        }
        String language = candidate.substring(3, lineEnd).trim();
        if (!language.isEmpty() && !"json".equalsIgnoreCase(language)) {
            return null;
        }
        if (!candidate.endsWith("```")) {
            return null;
        }
        String body = candidate.substring(lineEnd + 1, candidate.length() - 3).trim();
        return body.contains("```") ? null : body;
    }

    private String validateSchemaShape(JsonNode root) {
        if (!root.isObject()) {
            return "result must be a JSON object";
        }
        String rootFieldProblem = validateExactObjectFields(root, REQUIRED_ROOT_FIELDS, "result");
        if (rootFieldProblem != null) {
            return rootFieldProblem;
        }
        if (!isBoolean(root, "relevant") || !isText(root, "contentType") || !isText(root, "sentiment")
                || !isTextOrNull(root, "coreAppeal") || !isTextOrNull(root, "businessCategoryCandidate")
                || !isBoolean(root, "mediaInvolved") || !isBoolean(root, "regulatoryInvolved")
                || !isBoolean(root, "officialResponse") || !isBoolean(root, "manualReviewSuggested")
                || !isNumber(root, "confidence") || !isText(root, "modelName")
                || !isText(root, "modelVersion") || !isText(root, "promptVersion")
                || !isText(root, "analysisVersion") || !isTextOrNull(root, "fallbackReason")) {
            return "result contains a field with an incompatible JSON type";
        }

        JsonNode candidates = root.path("issueCodeCandidates");
        if (!candidates.isArray() || !allText(candidates)) {
            return "issueCodeCandidates must be an array of strings";
        }
        JsonNode signals = root.path("semanticRiskSignals");
        if (!signals.isObject()) {
            return "semanticRiskSignals must be an object";
        }
        String signalFieldsProblem = validateExactObjectFields(signals, REQUIRED_SIGNAL_FIELDS, "semanticRiskSignals");
        if (signalFieldsProblem != null) {
            return signalFieldsProblem;
        }
        for (String field : REQUIRED_SIGNAL_FIELDS) {
            if ("evidenceReliability".equals(field) ? !isNumber(signals, field) : !isBoolean(signals, field)) {
                return "semanticRiskSignals contains a field with an incompatible JSON type";
            }
        }

        JsonNode evidence = root.path("evidence");
        if (!evidence.isArray()) {
            return "evidence must be an array";
        }
        for (JsonNode item : evidence) {
            if (!item.isObject()) {
                return "each evidence item must be an object";
            }
            String evidenceFieldsProblem = validateExactObjectFields(item, REQUIRED_EVIDENCE_FIELDS, "evidence item");
            if (evidenceFieldsProblem != null) {
                return evidenceFieldsProblem;
            }
            if (!isText(item, "evidenceType") || !isText(item, "sourceType") || !isText(item, "quote") || !isText(item, "reason")) {
                return "evidence item contains a field with an incompatible JSON type";
            }
        }
        return null;
    }

    private String validateExactObjectFields(JsonNode object, Set<String> requiredFields, String objectName) {
        Set<String> actualFields = new LinkedHashSet<>();
        Iterator<String> iterator = object.fieldNames();
        iterator.forEachRemaining(actualFields::add);
        if (!actualFields.equals(requiredFields)) {
            return objectName + " must include exactly the V1 schema fields";
        }
        return null;
    }

    private boolean allText(JsonNode values) {
        for (JsonNode value : values) {
            if (!value.isTextual()) {
                return false;
            }
        }
        return true;
    }

    private boolean isBoolean(JsonNode object, String field) {
        return object.path(field).isBoolean();
    }

    private boolean isNumber(JsonNode object, String field) {
        return object.path(field).isNumber();
    }

    private boolean isText(JsonNode object, String field) {
        return object.path(field).isTextual();
    }

    private boolean isTextOrNull(JsonNode object, String field) {
        JsonNode value = object.path(field);
        return value.isTextual() || value.isNull();
    }
}
