package com.sunflower.reputationrisk.event.aggregation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile({"local", "mock-local", "event-aggregation"})
class ModelGatewayGreyZoneReviewService implements EventGreyZoneReviewService {
    static final String PROMPT_VERSION = "event-grey-zone-review-v1";
    private static final String SYSTEM = """
            你是舆情事件聚合灰区复核器。你只能判断候选舆情是否与既有事件代表内容属于同一事件。
            禁止创建新事件、禁止创造不存在的业务分类、禁止输出 Markdown。
            必须只输出 JSON：
            {"sameEvent":true,"confidence":0.82,"reasons":[],"conflicts":[],"manualReviewRequired":false}
            confidence 必须在 0 到 1 之间；无法确定时 sameEvent=false 且 manualReviewRequired=true。
            """;
    private final ObjectProvider<ModelGateway> gateways;
    private final ObjectMapper json;
    private final EventAggregationProperties properties;

    ModelGatewayGreyZoneReviewService(ObjectProvider<ModelGateway> gateways, ObjectMapper json, EventAggregationProperties properties) {
        this.gateways = gateways; this.json = json; this.properties = properties;
    }

    @Override public Optional<LlmGreyZoneReview> review(EventAggregationContent candidate, EventAggregationContent representative, MatchExplanation explanation) {
        if (!properties.isLlmReviewEnabled()) return Optional.empty();
        ModelGateway gateway = gateways.getIfAvailable();
        if (gateway == null) return Optional.empty();
        RuntimeException last = null;
        int attempts = Math.max(1, properties.getLlmMaxRetries() + 1);
        for (int attempt = 0; attempt < attempts; attempt++) {
            long started = System.nanoTime();
            try {
                ModelResponse response = gateway.invoke(new ModelRequest(SYSTEM, payload(candidate, representative, explanation), PROMPT_VERSION,
                        "event-grey-zone-" + UUID.randomUUID()));
                long duration = Math.max(1L, (System.nanoTime() - started) / 1_000_000L);
                return Optional.of(parse(response, duration));
            } catch (RuntimeException exception) {
                last = exception;
            }
        }
        return Optional.of(new LlmGreyZoneReview(false, 0d, List.of(), List.of("模型复核不可用"),
                true, null, null, PROMPT_VERSION, 0L, last == null ? "LLM_REVIEW_FAILED" : stable(last)));
    }

    private String payload(EventAggregationContent candidate, EventAggregationContent representative, MatchExplanation explanation) {
        try {
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("score", explanation.score());
            evidence.put("issueCodeMatched", explanation.issueCodeMatched());
            evidence.put("businessCategoryMatched", explanation.businessCategoryMatched());
            evidence.put("textSimilarity", explanation.textSimilarity());
            evidence.put("embeddingSimilarity", explanation.embeddingSimilarity());
            evidence.put("timeDifferenceHours", explanation.timeDifferenceHours());
            evidence.put("sameSourceUrl", explanation.sameSourceUrl());
            evidence.put("reasons", explanation.reasons());
            evidence.put("features", explanation.features());
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("eventRepresentative", content(representative));
            root.put("candidateOpinion", content(candidate));
            root.put("matchingEvidence", evidence);
            return json.writeValueAsString(root);
        } catch (Exception exception) {
            throw new IllegalStateException("cannot serialize grey-zone review payload", exception);
        }
    }

    private java.util.Map<String, Object> content(EventAggregationContent content) {
        return java.util.Map.of(
                "contentId", content.contentId(),
                "title", safe(content.title()),
                "summary", safe(limit(content.body(), 500)),
                "issueCode", safe(content.issueCode()),
                "businessCategory", safe(content.businessCategory()),
                "coreAppeal", safe(content.coreAppeal()),
                "currentRiskLevel", safe(content.currentRiskLevel()),
                "potentialRiskLevel", safe(content.potentialRiskLevel()),
                "publishedAt", content.publishedAt().toString()
        );
    }

    private LlmGreyZoneReview parse(ModelResponse response, long durationMs) {
        try {
            JsonNode root = json.readTree(response.content());
            if (!root.path("sameEvent").isBoolean() || !root.path("confidence").isNumber()
                    || !root.path("reasons").isArray() || !root.path("conflicts").isArray()
                    || !root.path("manualReviewRequired").isBoolean()) {
                throw new IllegalArgumentException("LLM grey-zone review JSON does not match required schema");
            }
            double confidence = root.path("confidence").asDouble();
            if (confidence < 0d || confidence > 1d) throw new IllegalArgumentException("LLM confidence is outside [0,1]");
            return new LlmGreyZoneReview(root.path("sameEvent").asBoolean(), confidence, strings(root.path("reasons")),
                    strings(root.path("conflicts")), root.path("manualReviewRequired").asBoolean(),
                    response.modelName(), response.modelVersion(), PROMPT_VERSION, durationMs, null);
        } catch (Exception exception) {
            return new LlmGreyZoneReview(false, 0d, List.of(), List.of("模型输出未通过结构化校验"),
                    true, response.modelName(), response.modelVersion(), PROMPT_VERSION, durationMs, stable(exception));
        }
    }

    private List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        for (JsonNode item : array) if (item.isTextual()) values.add(item.asText());
        return List.copyOf(values);
    }
    private String safe(String value) { return value == null ? "" : value; }
    private String limit(String value, int max) { if (value == null || value.length() <= max) return value; return value.substring(0, max); }
    private String stable(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message.substring(0, Math.min(message.length(), 512));
    }
}
