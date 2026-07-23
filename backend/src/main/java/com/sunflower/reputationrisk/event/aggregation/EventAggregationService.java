package com.sunflower.reputationrisk.event.aggregation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** M3 execution boundary. It never queries offline evaluation labels or pre-generated event membership. */
@Service
@Profile("mock-local")
public class EventAggregationService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final ObjectMapper json;
    private final EventAggregationProperties properties;
    private final DemoManifestReader manifestReader;
    private final RuleEventAggregator aggregator;
    private final DistributedIdGenerator ids;

    public EventAggregationService(JdbcTemplate jdbc, TransactionTemplate transactions, ObjectMapper json,
                                   EventAggregationProperties properties, DemoManifestReader manifestReader,
                                   RuleEventAggregator aggregator, DistributedIdGenerator ids) {
        this.jdbc = jdbc; this.transactions = transactions; this.json = json; this.properties = properties;
        this.manifestReader = manifestReader; this.aggregator = aggregator; this.ids = ids;
    }

    public EventAggregationExecution aggregate() {
        properties.validate();
        DemoManifestReader.DemoManifest manifest = manifestReader.read(properties.getDemoManifest());
        String traceId = "m3-event-aggregation-" + UUID.randomUUID();
        long runId = createRun(traceId, manifest);
        try {
            EventAggregationExecution result = transactions.execute(status -> aggregateInTransaction(traceId, runId, manifest));
            if (result == null) throw new IllegalStateException("event aggregation produced no result");
            return result;
        } catch (RuntimeException exception) {
            jdbc.update("UPDATE event_aggregation_run SET process_status = 'FAILED', error_message = ?, completed_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                    safeMessage(exception), runId);
            throw exception;
        }
    }

    private EventAggregationExecution aggregateInTransaction(String traceId, long runId, DemoManifestReader.DemoManifest manifest) {
        LoadedInput loaded = loadInput(manifest.contentIds());
        EventAggregationPlan plan = aggregator.aggregate(loaded.aggregateCandidates());
        List<ContentProcessResult> results = new ArrayList<>(loaded.preResults());
        results.addAll(plan.processed());
        int aggregated = (int) results.stream().filter(result -> "AGGREGATED".equals(result.status())).count();
        int skipped = (int) results.stream().filter(result -> "SKIPPED".equals(result.status())).count();
        int failed = (int) results.stream().filter(result -> "FAILED".equals(result.status())).count();
        int relationCount = 0;
        Map<Long, Long> eventIdsByContent = new HashMap<>();
        if (!properties.isDryRun()) {
            jdbc.update("DELETE FROM event_content_relation WHERE aggregation_key = ?", properties.getAggregationKey());
            jdbc.update("DELETE FROM public_opinion_event WHERE aggregation_key = ?", properties.getAggregationKey());
            for (EventClusterPlan event : plan.events()) {
                long eventId = persistEvent(event);
                for (EventAggregationContent member : event.members()) {
                    persistRelation(runId, eventId, member, event.explanations().get(member.contentId()));
                    eventIdsByContent.put(member.contentId(), eventId);
                    relationCount++;
                }
            }
        }
        persistDetails(runId, results, eventIdsByContent, plan);
        int singleton = (int) plan.events().stream().filter(event -> event.members().size() == 1).count();
        int maxSize = plan.events().stream().mapToInt(event -> event.members().size()).max().orElse(0);
        jdbc.update("UPDATE event_aggregation_run SET process_status = 'SUCCESS', input_count = ?, aggregated_count = ?, skipped_count = ?, "
                        + "failed_count = ?, event_count = ?, relation_count = ?, completed_at = CURRENT_TIMESTAMP(3), error_message = NULL WHERE id = ?",
                manifest.contentIds().size(), aggregated, skipped, failed, plan.events().size(), properties.isDryRun() ? 0 : relationCount, runId);
        return new EventAggregationExecution(traceId, properties.getAggregationKey(), properties.isDryRun(), manifest.contentIds().size(),
                plan.validAnalysisCount(), aggregated, skipped, failed, plan.events().size(), properties.isDryRun() ? 0 : relationCount,
                singleton, maxSize, List.copyOf(results), plan.events());
    }

    private long createRun(String traceId, DemoManifestReader.DemoManifest manifest) {
        long id = ids.nextId();
        jdbc.update("INSERT INTO event_aggregation_run (id, public_id, trace_id, aggregation_key, manifest_path, manifest_sha256, process_status, started_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'RUNNING', CURRENT_TIMESTAMP(3))",
                id, PublicIdCodec.encode("AGR", null, id), traceId, properties.getAggregationKey(), manifest.path().toString(), manifest.sha256());
        return id;
    }

    private LoadedInput loadInput(List<Long> ids) {
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        List<Object> arguments = new ArrayList<>();
        arguments.add(properties.getAnalysisKey()); arguments.addAll(ids); arguments.add(properties.getDataVersion());
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT r.id, r.title, r.content_text, r.source_url, r.published_at, r.data_version, "
                        + "p.platform_code, COALESCE(account.follower_count, 0) AS follower_count, "
                        + "COALESCE((SELECT MAX(metric.like_count + metric.favorite_count + metric.comment_count + metric.repost_count + metric.share_count) "
                        + "FROM metric_snapshot metric WHERE metric.content_id = r.id), 0) AS engagement, "
                        + "analysis.relevance_code, analysis.business_category_code, analysis.issue_code, analysis.risk_level_code AS current_risk_level_code, "
                        + "analysis.potential_risk_level_code, analysis.confidence, analysis.result_json "
                        + "FROM raw_public_opinion r JOIN source_platform p ON p.id = r.platform_id "
                        + "LEFT JOIN publisher_account account ON account.id = r.publisher_id "
                        + "LEFT JOIN content_analysis analysis ON analysis.content_id = r.id AND analysis.analysis_key = ? "
                        + "AND analysis.analysis_status = 'SUCCESS' WHERE r.id IN (" + placeholders + ") "
                        + "AND r.is_simulated = 1 AND r.data_version = ? ORDER BY r.published_at ASC, r.id ASC",
                arguments.toArray());
        Map<Long, Map<String, Object>> byId = new HashMap<>();
        for (Map<String, Object> row : rows) byId.put(((Number) row.get("id")).longValue(), row);
        List<ContentProcessResult> preResults = new ArrayList<>();
        List<EventAggregationContent> candidates = new ArrayList<>();
        for (Long id : ids) {
            Map<String, Object> row = byId.get(id);
            if (row == null) { preResults.add(new ContentProcessResult(id, "FAILED", "INVALID_DEMO_CONTENT_ID")); continue; }
            if (row.get("relevance_code") == null) { preResults.add(new ContentProcessResult(id, "SKIPPED", "MISSING_SUCCESS_ANALYSIS")); continue; }
            candidates.add(toContent(row));
        }
        return new LoadedInput(List.copyOf(candidates), List.copyOf(preResults));
    }

    private EventAggregationContent toContent(Map<String, Object> row) {
        JsonNode result = jsonNode((String) row.get("result_json"));
        return new EventAggregationContent(((Number) row.get("id")).longValue(), string(row, "title"), string(row, "content_text"),
                string(row, "source_url"), string(row, "platform_code"), string(row, "business_category_code"), string(row, "issue_code"),
                string(row, "relevance_code"), risk(string(row, "current_risk_level_code")), risk(string(row, "potential_risk_level_code")),
                result.path("coreAppeal").isNull() ? null : result.path("coreAppeal").asText(null), number(row, "confidence"),
                number(row, "engagement"), number(row, "follower_count"), localDateTime(row.get("published_at")), string(row, "data_version"));
    }

    private long persistEvent(EventClusterPlan event) {
        String basis = json(Map.of("aggregationKey", properties.getAggregationKey(), "fingerprint", event.fingerprint(),
                "representativeContentId", event.representative().contentId(), "memberContentIds", event.members().stream().map(EventAggregationContent::contentId).sorted().toList()));
        long id = ids.nextId();
        String code = PublicIdCodec.encode("EVT", null, id);
        jdbc.update("INSERT INTO public_opinion_event (id, event_code, aggregation_key, aggregation_fingerprint, event_title, event_summary, "
                        + "business_topic_code, issue_code, current_risk_level, potential_risk_level, priority_code, status_code, event_start_at, event_end_at, "
                        + "representative_content_id, aggregation_basis, version, is_simulated, data_version) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ANALYZED', ?, ?, ?, CAST(? AS JSON), 0, 1, ?) ",
                id, code, properties.getAggregationKey(), event.fingerprint(), event.eventTitle(), event.eventSummary(), event.businessCategory(), event.issueCode(),
                event.currentRisk(), event.potentialRisk(), RiskLevelOrder.max(event.currentRisk(), event.potentialRisk()), event.startAt(), event.endAt(),
                event.representative().contentId(), basis, event.representative().dataVersion());
        return id;
    }

    private void persistRelation(long runId, long eventId, EventAggregationContent member, MatchExplanation explanation) {
        long id = ids.nextId();
        jdbc.update("INSERT INTO event_content_relation (id, public_id, event_id, content_id, relation_type_code, aggregation_key, aggregation_basis, is_primary, "
                        + "relation_confidence, related_at, is_simulated, data_version) VALUES (?, ?, ?, ?, 'PRIMARY_CONTENT', ?, CAST(? AS JSON), 1, ?, ?, 1, ?)",
                id, PublicIdCodec.encode("ECR", null, id), eventId, member.contentId(), properties.getAggregationKey(), json(explanation), BigDecimal.valueOf(explanation.score()), member.publishedAt(), member.dataVersion());
        persistSemanticMatchAudit(runId, eventId, member, explanation);
    }

    private void persistSemanticMatchAudit(long runId, long eventId, EventAggregationContent member, MatchExplanation explanation) {
        long id = ids.nextId();
        jdbc.update("INSERT INTO event_semantic_match_audit (id, public_id, run_id, aggregation_key, candidate_content_id, matched_content_id, event_id, "
                        + "decision_stage, decision_code, final_score, feature_json, recall_reasons_json, embedding_enabled, embedding_model, embedding_similarity, "
                        + "llm_review_used, llm_same_event, llm_confidence, llm_model_name, llm_model_version, llm_prompt_version, llm_duration_ms, "
                        + "degradation_reason, is_simulated, data_version) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS JSON), CAST(? AS JSON), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)",
                id, PublicIdCodec.encode("ESM", null, id), runId, properties.getAggregationKey(), member.contentId(), explanation.matchedContentId(), eventId,
                explanation.decisionStage(), explanation.decisionCode(), BigDecimal.valueOf(explanation.score()), json(explanation.features()),
                json(explanation.reasons()), explanation.embeddingUsed() ? 1 : 0, explanation.embeddingModel(), decimal(explanation.embeddingSimilarity()),
                explanation.llmReviewUsed() ? 1 : 0, bool(explanation.llmSameEvent()), decimal(explanation.llmConfidence()), explanation.llmModelName(),
                explanation.llmModelVersion(), explanation.llmPromptVersion(), explanation.llmDurationMs(), explanation.degradationReason(), member.dataVersion());
    }

    private void persistDetails(long runId, List<ContentProcessResult> results, Map<Long, Long> eventIds, EventAggregationPlan plan) {
        Map<Long, MatchExplanation> explanations = plan.events().stream().flatMap(event -> event.explanations().entrySet().stream())
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        for (ContentProcessResult result : results) {
            MatchExplanation explanation = explanations.get(result.contentId());
            long id = ids.nextId();
            jdbc.update("INSERT INTO event_aggregation_detail (id, public_id, run_id, content_id, process_status, reason_code, event_id, match_score, aggregation_basis) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS JSON))",
                    id, PublicIdCodec.encode("AGD", null, id), runId, result.contentId(), result.status(), result.reasonCode(), eventIds.get(result.contentId()),
                    explanation == null ? null : BigDecimal.valueOf(explanation.score()), explanation == null ? null : json(explanation));
        }
    }

    private JsonNode jsonNode(String raw) { try { return raw == null ? json.createObjectNode() : json.readTree(raw); } catch (JsonProcessingException exception) { throw new IllegalStateException("stored analysis result_json is invalid", exception); } }
    private String json(Object value) { try { return json.writeValueAsString(value); } catch (JsonProcessingException exception) { throw new IllegalStateException("cannot serialize aggregation basis", exception); } }
    private BigDecimal decimal(Double value) { return value == null ? null : BigDecimal.valueOf(value); }
    private Integer bool(Boolean value) { return value == null ? null : value ? 1 : 0; }
    private String string(Map<String, Object> row, String key) { Object value = row.get(key); return value == null ? null : String.valueOf(value); }
    private long number(Map<String, Object> row, String key) { Object value = row.get(key); return value == null ? 0L : ((Number) value).longValue(); }
    private String risk(String value) { return RiskLevelOrder.rank(value) < 0 ? "LOW" : value; }
    private LocalDateTime localDateTime(Object value) { return value instanceof Timestamp time ? time.toLocalDateTime() : (LocalDateTime) value; }
    private String safeMessage(Exception exception) { String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(); return message.substring(0, Math.min(message.length(), 2048)); }
    private record LoadedInput(List<EventAggregationContent> aggregateCandidates, List<ContentProcessResult> preResults) { }
}
