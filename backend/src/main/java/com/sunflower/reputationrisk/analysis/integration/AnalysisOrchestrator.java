package com.sunflower.reputationrisk.analysis.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.AgentOutputValidator;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentRequest;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.analysis.agent.FallbackAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.LatestMetrics;
import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleSet;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.BusinessCategoryMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDefinitionMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskLevelConfigMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleSetMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskTriggerRuleMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Persists only validated Agent semantic analysis under its own analysis key. It deliberately does
 * not read Ground Truth, resolve departments, create work orders, or mutate event state.
 */
@Service
@Profile("mock-local")
public class AnalysisOrchestrator {
    private static final String UNCLASSIFIED = "UNCLASSIFIED";
    private static final Logger LOGGER = LoggerFactory.getLogger(AnalysisOrchestrator.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final BusinessClock clock;
    private final AnalysisAgent agent;
    private final AgentOutputValidator outputValidator;
    private final AgentBusinessDictionaryValidator dictionaryValidator;
    private final RiskRuleSetMapper riskRuleSets;
    private final RiskLevelConfigMapper riskLevels;
    private final RiskTriggerRuleMapper riskTriggers;
    private final AgentRiskScoringService riskScoring;
    private final DistributedIdGenerator ids;

    @Autowired
    public AnalysisOrchestrator(
            JdbcTemplate jdbc,
            ObjectMapper json,
            BusinessClock clock,
            AnalysisAgent agent,
            AgentOutputValidator outputValidator,
            BusinessCategoryMapper businessCategories,
            IssueDefinitionMapper issues,
            RiskRuleSetMapper riskRuleSets,
            RiskLevelConfigMapper riskLevels,
            RiskTriggerRuleMapper riskTriggers,
            DistributedIdGenerator ids
    ) {
        this(jdbc, json, clock, agent, outputValidator,
                new AgentBusinessDictionaryValidator(businessCategories, issues),
                riskRuleSets, riskLevels, riskTriggers, new AgentRiskScoringService(), ids);
    }

    AnalysisOrchestrator(
            JdbcTemplate jdbc,
            ObjectMapper json,
            BusinessClock clock,
            AnalysisAgent agent,
            AgentOutputValidator outputValidator,
            AgentBusinessDictionaryValidator dictionaryValidator,
            RiskRuleSetMapper riskRuleSets,
            RiskLevelConfigMapper riskLevels,
            RiskTriggerRuleMapper riskTriggers,
            AgentRiskScoringService riskScoring,
            DistributedIdGenerator ids
    ) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.json = Objects.requireNonNull(json, "json");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.agent = Objects.requireNonNull(agent, "agent");
        this.outputValidator = Objects.requireNonNull(outputValidator, "outputValidator");
        this.dictionaryValidator = Objects.requireNonNull(dictionaryValidator, "dictionaryValidator");
        this.riskRuleSets = Objects.requireNonNull(riskRuleSets, "riskRuleSets");
        this.riskLevels = Objects.requireNonNull(riskLevels, "riskLevels");
        this.riskTriggers = Objects.requireNonNull(riskTriggers, "riskTriggers");
        this.riskScoring = Objects.requireNonNull(riskScoring, "riskScoring");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    public int analyzeBatch(String dataVersion) {
        return analyzeBatch(dataVersion, 1, 0, AgentAnalysisRunMode.ALL);
    }

    /**
     * Uses a bounded caller-selected pool for explicit batch runs. The default remains serial so
     * ordinary local usage cannot accidentally burst external model traffic.
     */
    public int analyzeBatch(String dataVersion, int parallelism) {
        return analyzeBatch(dataVersion, parallelism, 0, AgentAnalysisRunMode.ALL);
    }

    /** maxContents=0 means the complete data version; a positive value supports safe diagnostics. */
    public int analyzeBatch(String dataVersion, int parallelism, int maxContents) {
        return analyzeBatch(dataVersion, parallelism, maxContents, AgentAnalysisRunMode.ALL);
    }

    public int analyzeBatch(String dataVersion, int parallelism, int maxContents, AgentAnalysisRunMode runMode) {
        return analyzeBatch(dataVersion, parallelism, maxContents, runMode, List.of());
    }

    /** Explicit IDs are reprocessed even when a prior llm-analysis-v1 row already exists. */
    public int analyzeBatch(String dataVersion, int parallelism, int maxContents, AgentAnalysisRunMode runMode,
                            List<Long> explicitContentIds) {
        if (parallelism < 1 || parallelism > 16) {
            throw new IllegalArgumentException("agent analysis parallelism must be between 1 and 16");
        }
        if (maxContents < 0) {
            throw new IllegalArgumentException("agent analysis max contents must not be negative");
        }
        Objects.requireNonNull(runMode, "runMode");
        List<Long> requestedIds = explicitContentIds == null ? List.of() : explicitContentIds.stream()
                .filter(Objects::nonNull).distinct().toList();
        if (runMode == AgentAnalysisRunMode.EXPLICIT_IDS && requestedIds.isEmpty()) {
            throw new IllegalArgumentException("EXPLICIT_IDS mode requires at least one agent-analysis.content-ids value");
        }
        List<Long> contentIds = runMode == AgentAnalysisRunMode.MISSING_ONLY
                ? jdbc.queryForList("SELECT r.id FROM raw_public_opinion r LEFT JOIN content_analysis a "
                                + "ON a.content_id = r.id AND a.analysis_key = ? WHERE r.is_simulated = 1 "
                                + "AND r.data_version = ? AND a.content_id IS NULL ORDER BY r.id",
                        Long.class, AgentAnalysisVersion.KEY, dataVersion)
                : runMode == AgentAnalysisRunMode.EXPLICIT_IDS
                ? explicitIdsForDataVersion(dataVersion, requestedIds)
                : jdbc.queryForList("SELECT id FROM raw_public_opinion WHERE is_simulated = 1 "
                        + "AND data_version = ? ORDER BY id", Long.class, dataVersion);
        if (maxContents > 0 && contentIds.size() > maxContents) {
            contentIds = contentIds.subList(0, maxContents);
        }
        if (parallelism == 1) {
            int completed = 0;
            for (Long contentId : contentIds) {
                completed += analyzeOneIsolated(contentId);
            }
            logRunSummary(dataVersion);
            return completed;
        }
        try (ExecutorService executor = Executors.newFixedThreadPool(parallelism)) {
            List<Future<Integer>> tasks = contentIds.stream()
                    .map(contentId -> executor.submit(() -> analyzeOneIsolated(contentId))).toList();
            int completed = 0;
            for (Future<Integer> task : tasks) {
                completed += task.get();
            }
            logRunSummary(dataVersion);
            return completed;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Agent analysis batch was interrupted", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Agent analysis batch failed", exception.getCause());
        }
    }

    private List<Long> explicitIdsForDataVersion(String dataVersion, List<Long> requestedIds) {
        String placeholders = String.join(",", java.util.Collections.nCopies(requestedIds.size(), "?"));
        List<Object> arguments = new ArrayList<>(requestedIds);
        arguments.add(dataVersion);
        List<Long> existingIds = jdbc.queryForList("SELECT id FROM raw_public_opinion WHERE id IN (" + placeholders
                        + ") AND is_simulated = 1 AND data_version = ? ORDER BY id",
                Long.class, arguments.toArray());
        if (existingIds.size() != requestedIds.size()) {
            List<Long> missing = requestedIds.stream().filter(id -> !existingIds.contains(id)).toList();
            throw new IllegalArgumentException("explicit content IDs are not available in the selected data version: " + missing);
        }
        return existingIds;
    }

    private int analyzeOneIsolated(long contentId) {
        try {
            return analyzeOne(contentId);
        } catch (RuntimeException exception) {
            recordPersistenceFailure(contentId, exception);
            LOGGER.warn("llm_content_analysis_failed contentId={} failureType={} rootType={} sqlState={} sqlErrorCode={} detail={}",
                    contentId, exception.getClass().getSimpleName(), rootCause(exception).getClass().getSimpleName(),
                    sqlState(exception), sqlErrorCode(exception), safeFailureDetail(rootCause(exception)));
            return 1;
        }
    }

    /** Upserts only {@value AgentAnalysisVersion#KEY}; rule-analysis-v1 is never selected or updated here. */
    public int analyzeOne(long contentId) {
        AgentContentContext context = loadContext(contentId);
        AnalysisAgentResult result = runAgentSafely(context.request());
        AgentBusinessDictionaryValidator.DictionaryValidationResult dictionary = dictionaryValidator.validate(result);
        boolean fallbackUsed = result.fallbackReason() != null && !result.fallbackReason().isBlank();

        RiskRuleSet ruleSet = null;
        AgentRiskScoringService.AgentRiskScores risks = null;
        if (!fallbackUsed) {
            ruleSet = requireEffectiveRuleSet();
            List<RiskLevelConfig> levels = riskLevels.findByRuleSetId(ruleSet.getId());
            List<RiskTriggerRule> triggers = riskTriggers.findEnabledByRuleSetId(ruleSet.getId());
            risks = riskScoring.calculate(result, context.request().latestMetrics(), context.previousEngagement(),
                    context.crossPlatformSignal(), levels, triggers);
        }
        boolean manualReview = requiresManualReview(result, dictionary, fallbackUsed, risks);
        String manualReviewReason = manualReviewReason(result, dictionary, fallbackUsed, risks);
        persist(context.contentId(), result, dictionary, fallbackUsed, ruleSet, risks, manualReview, manualReviewReason);
        return 1;
    }

    private AnalysisAgentResult runAgentSafely(AnalysisAgentRequest request) {
        try {
            AnalysisAgentResult result = agent.analyze(request);
            return outputValidator.validateOrThrow(request, result);
        } catch (RuntimeException exception) {
            return new FallbackAnalysisAgent(outputValidator,
                    "Agent 编排未得到可校验结果（AGENT_EXECUTION_FAILURE），已降级为人工复核。").analyze(request);
        }
    }

    private RiskRuleSet requireEffectiveRuleSet() {
        RiskRuleSet set = riskRuleSets.findEffectiveAt(clock.now());
        if (set == null) {
            throw new IllegalStateException("No published risk rule set is effective for Agent analysis");
        }
        return set;
    }

    private AgentContentContext loadContext(long contentId) {
        Map<String, Object> row = jdbc.queryForMap("SELECT r.id, r.source_content_id, r.title, r.content_text, r.published_at, "
                + "p.platform_code, COALESCE(a.publisher_type_code, 'UNKNOWN') AS publisher_type_code "
                + "FROM raw_public_opinion r JOIN source_platform p ON p.id = r.platform_id "
                + "LEFT JOIN publisher_account a ON a.id = r.publisher_id WHERE r.id = ?", contentId);
        List<Map<String, Object>> snapshots = jdbc.queryForList("SELECT snapshot_at, like_count, comment_count, repost_count, "
                + "share_count, view_count, favorite_count FROM metric_snapshot WHERE content_id = ? "
                + "ORDER BY snapshot_at DESC LIMIT 2", contentId);
        LocalDateTime publishedAt = localDateTime(row.get("published_at"));
        LatestMetrics latestMetrics = snapshots.isEmpty() ? new LatestMetrics(publishedAt, 0, 0, 0, 0, 0)
                : latestMetrics(snapshots.getFirst());
        long previousEngagement = snapshots.size() < 2 ? 0 : engagement(snapshots.get(1));
        List<String> comments = jdbc.queryForList("SELECT comment_text FROM public_opinion_comment WHERE content_id = ? "
                + "ORDER BY published_at, id LIMIT 12", String.class, contentId);
        String commentSummary = String.join("\n", comments);
        boolean crossPlatform = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 "
                + "FROM content_propagation_relation relation_row "
                + "JOIN raw_public_opinion source_content ON source_content.id = relation_row.source_content_id "
                + "JOIN raw_public_opinion target_content ON target_content.id = relation_row.target_content_id "
                + "WHERE (relation_row.source_content_id = ? OR relation_row.target_content_id = ?) "
                + "AND source_content.platform_id <> target_content.platform_id)", Boolean.class, contentId, contentId));
        AnalysisAgentRequest request = new AnalysisAgentRequest(
                String.valueOf(row.get("source_content_id")), String.valueOf(row.get("platform_code")),
                String.valueOf(row.get("publisher_type_code")), row.get("title") == null ? "" : String.valueOf(row.get("title")),
                String.valueOf(row.get("content_text")), commentSummary, publishedAt, latestMetrics,
                "agent-analysis-content-" + contentId);
        return new AgentContentContext(contentId, request, previousEngagement, crossPlatform);
    }

    private LatestMetrics latestMetrics(Map<String, Object> row) {
        return new LatestMetrics(localDateTime(row.get("snapshot_at")), number(row, "like_count"), number(row, "comment_count"),
                number(row, "repost_count"), number(row, "share_count"), number(row, "view_count"));
    }

    private long engagement(Map<String, Object> row) {
        return number(row, "like_count") + number(row, "favorite_count") + number(row, "comment_count")
                + number(row, "repost_count") + number(row, "share_count");
    }

    private long number(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? 0 : ((Number) value).longValue();
    }

    private LocalDateTime localDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        throw new IllegalStateException("Expected a SQL timestamp from content query");
    }

    private boolean requiresManualReview(
            AnalysisAgentResult result,
            AgentBusinessDictionaryValidator.DictionaryValidationResult dictionary,
            boolean fallbackUsed,
            AgentRiskScoringService.AgentRiskScores risks
    ) {
        return fallbackUsed || Boolean.TRUE.equals(result.manualReviewSuggested())
                || (Boolean.TRUE.equals(result.relevant()) && dictionary.acceptedIssueCodeCandidates().isEmpty())
                || dictionary.hasRejectedCandidates() || (risks != null && risks.manualReviewRequired());
    }

    private String manualReviewReason(
            AnalysisAgentResult result,
            AgentBusinessDictionaryValidator.DictionaryValidationResult dictionary,
            boolean fallbackUsed,
            AgentRiskScoringService.AgentRiskScores risks
    ) {
        List<String> reasons = new ArrayList<>();
        if (fallbackUsed) {
            reasons.add("Agent fallback");
        }
        if (Boolean.TRUE.equals(result.manualReviewSuggested())) {
            reasons.add("Agent suggested review");
        }
        if (Boolean.TRUE.equals(result.relevant()) && dictionary.acceptedIssueCodeCandidates().isEmpty()) {
            reasons.add("No enabled issue candidate");
        }
        if (dictionary.hasRejectedCandidates()) {
            reasons.add("Dictionary candidate rejected");
        }
        if (risks != null && risks.manualReviewRequired()) {
            reasons.add("Configured risk rule requires review");
        }
        return reasons.isEmpty() ? null : String.join("; ", reasons);
    }

    private void persist(
            long contentId,
            AnalysisAgentResult result,
            AgentBusinessDictionaryValidator.DictionaryValidationResult dictionary,
            boolean fallbackUsed,
            RiskRuleSet ruleSet,
            AgentRiskScoringService.AgentRiskScores risks,
            boolean manualReview,
            String manualReviewReason
    ) {
        String resultJson = serializeResult(result, dictionary, fallbackUsed, ruleSet, risks, manualReview);
        String businessCategory = dictionary.acceptedBusinessCategoryCandidate();
        String issueCode = dictionary.acceptedIssueCodeCandidates().isEmpty()
                ? null : dictionary.acceptedIssueCodeCandidates().getFirst();
        String riskLevel = risks == null ? UNCLASSIFIED : risks.currentRiskLevel();
        String potentialRiskLevel = risks == null ? UNCLASSIFIED : risks.potentialRiskLevel();
        BigDecimal currentScore = risks == null ? null : risks.currentRiskScore();
        BigDecimal potentialScore = risks == null ? null : risks.potentialRiskScore();
        long id = ids.nextId();
        jdbc.update("INSERT INTO content_analysis (id, public_id, content_id, analysis_version, analysis_key, relevance_code, "
                        + "content_category_code, sentiment_code, business_topic_code, business_category_code, issue_code, "
                        + "risk_level_code, potential_risk_level_code, current_risk_score, potential_risk_score, risk_type_code, "
                        + "is_complaint, involves_regulation, is_media_report, is_official_response, need_manual_review, "
                        + "manual_review_reason, confidence, analysis_source_code, label_version, rule_set_code, rule_set_version, "
                        + "rule_source, model_name, model_version, prompt_version, result_json, raw_model_output, analysis_status, "
                        + "failure_reason, attempt_count, duration_ms, analyzed_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE relevance_code = VALUES(relevance_code), "
                        + "content_category_code = VALUES(content_category_code), sentiment_code = VALUES(sentiment_code), "
                        + "business_topic_code = VALUES(business_topic_code), business_category_code = VALUES(business_category_code), "
                        + "issue_code = VALUES(issue_code), risk_level_code = VALUES(risk_level_code), "
                        + "potential_risk_level_code = VALUES(potential_risk_level_code), current_risk_score = VALUES(current_risk_score), "
                        + "potential_risk_score = VALUES(potential_risk_score), is_complaint = VALUES(is_complaint), "
                        + "involves_regulation = VALUES(involves_regulation), is_media_report = VALUES(is_media_report), "
                        + "is_official_response = VALUES(is_official_response), need_manual_review = VALUES(need_manual_review), "
                        + "manual_review_reason = VALUES(manual_review_reason), confidence = VALUES(confidence), "
                        + "label_version = VALUES(label_version), rule_set_code = VALUES(rule_set_code), "
                        + "rule_set_version = VALUES(rule_set_version), rule_source = VALUES(rule_source), model_name = VALUES(model_name), "
                        + "model_version = VALUES(model_version), prompt_version = VALUES(prompt_version), result_json = VALUES(result_json), "
                        + "raw_model_output = VALUES(raw_model_output), analysis_status = VALUES(analysis_status), "
                        + "failure_reason = VALUES(failure_reason), attempt_count = VALUES(attempt_count), duration_ms = VALUES(duration_ms), "
                        + "analyzed_at = VALUES(analyzed_at)",
                id, PublicIdCodec.encode("ANL", null, id), contentId, AgentAnalysisVersion.SEQUENCE, AgentAnalysisVersion.KEY,
                Boolean.TRUE.equals(result.relevant()) ? "RELEVANT" : "IRRELEVANT", result.contentType(), result.sentiment(),
                businessCategory == null ? UNCLASSIFIED : businessCategory, businessCategory, issueCode, riskLevel, potentialRiskLevel,
                currentScore, potentialScore, "COMPLAINT_RECORD".equals(result.contentType()), result.regulatoryInvolved(),
                result.mediaInvolved(), result.officialResponse(), manualReview, manualReviewReason,
                BigDecimal.valueOf(result.confidence()), AgentAnalysisVersion.SOURCE, AgentAnalysisVersion.LABEL_VERSION,
                ruleSet == null ? null : ruleSet.getRuleSetCode(), ruleSet == null ? null : ruleSet.getVersionNo(),
                ruleSet == null ? "DEMO_BASELINE" : ruleSet.getRuleSource(), result.modelName(), result.modelVersion(),
                result.promptVersion(), resultJson, result.rawModelOutput(),
                fallbackUsed ? "FALLBACK" : "SUCCESS", fallbackUsed ? truncate(result.fallbackReason(), 512) : null,
                Math.max(1, result.attemptCount()), Math.max(0L, result.durationMs()), clock.now());
    }

    private String serializeResult(
            AnalysisAgentResult result,
            AgentBusinessDictionaryValidator.DictionaryValidationResult dictionary,
            boolean fallbackUsed,
            RiskRuleSet ruleSet,
            AgentRiskScoringService.AgentRiskScores risks,
            boolean manualReview
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("isRelevant", result.relevant());
        payload.put("sentimentCode", result.sentiment());
        payload.put("stanceCode", "UNKNOWN");
        payload.put("contentTypeCode", result.contentType());
        payload.put("primaryBusinessCategoryCode", dictionary.acceptedBusinessCategoryCandidate());
        payload.put("issueCode", dictionary.acceptedIssueCodeCandidates().isEmpty()
                ? null : dictionary.acceptedIssueCodeCandidates().getFirst());
        payload.put("coreAppeal", result.coreAppeal());
        payload.put("riskTypeCodes", riskTypeCodes(result));
        payload.put("currentRiskLevel", risks == null ? UNCLASSIFIED : risks.currentRiskLevel());
        payload.put("potentialRiskLevel", risks == null ? UNCLASSIFIED : risks.potentialRiskLevel());
        payload.put("needHandling", manualReview);
        payload.put("confidence", result.confidence());
        payload.put("evidence", result.evidence());
        ContentAnalysisSchemaValidator.validate(payload);
        try {
            return json.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize Agent analysis result", exception);
        }
    }

    private List<String> riskTypeCodes(AnalysisAgentResult result) {
        Map<String, Boolean> signals = Map.of(
                "CONSUMER_RIGHTS", result.semanticRiskSignals().consumerRightsRisk(),
                "LEGAL", result.semanticRiskSignals().legalRisk(),
                "REGULATORY", result.semanticRiskSignals().regulatoryRisk(),
                "DATA_SECURITY", result.semanticRiskSignals().dataSecurityRisk(),
                "FUND_SECURITY", result.semanticRiskSignals().fundSecurityRisk(),
                "SUSPECTED_FRAUD", result.semanticRiskSignals().suspectedFraudRisk(),
                "MISLEADING_MARKETING", result.semanticRiskSignals().misleadingMarketingRisk(),
                "COLLECTION_COMPLIANCE", result.semanticRiskSignals().collectionComplianceRisk());
        return signals.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).sorted().toList();
    }

    private void recordPersistenceFailure(long contentId, RuntimeException exception) {
        String fallbackJson = "{\"isRelevant\":false,\"sentimentCode\":\"UNKNOWN\",\"stanceCode\":\"UNKNOWN\","
                + "\"contentTypeCode\":\"UNKNOWN\",\"primaryBusinessCategoryCode\":null,\"issueCode\":null,"
                + "\"coreAppeal\":null,\"riskTypeCodes\":[],\"currentRiskLevel\":\"UNCLASSIFIED\","
                + "\"potentialRiskLevel\":\"UNCLASSIFIED\",\"needHandling\":true,\"confidence\":0,\"evidence\":[]}";
        long id = ids.nextId();
        jdbc.update("INSERT INTO content_analysis (id, public_id, content_id, analysis_version, analysis_key, relevance_code, content_category_code, "
                        + "sentiment_code, business_topic_code, risk_level_code, potential_risk_level_code, is_complaint, "
                        + "involves_regulation, is_media_report, is_official_response, need_manual_review, manual_review_reason, "
                        + "confidence, analysis_source_code, label_version, result_json, analysis_status, failure_reason, "
                        + "attempt_count, duration_ms, analyzed_at) VALUES (?, ?, ?, ?, ?, 'IRRELEVANT', 'UNKNOWN', 'UNKNOWN', "
                        + "'UNCLASSIFIED', 'UNCLASSIFIED', 'UNCLASSIFIED', 0, 0, 0, 0, 1, 'Persistence failure', 0, ?, ?, ?, "
                        + "'FAILED', ?, 1, 0, ?) ON DUPLICATE KEY UPDATE result_json = VALUES(result_json), analysis_status = VALUES(analysis_status), "
                        + "failure_reason = VALUES(failure_reason), analyzed_at = VALUES(analyzed_at)",
                id, PublicIdCodec.encode("ANL", null, id), contentId, AgentAnalysisVersion.SEQUENCE, AgentAnalysisVersion.KEY, AgentAnalysisVersion.SOURCE,
                AgentAnalysisVersion.LABEL_VERSION, fallbackJson, truncate(exception.getClass().getSimpleName(), 512), clock.now());
    }

    private void logRunSummary(String dataVersion) {
        Map<String, Object> summary = jdbc.queryForMap("SELECT COUNT(*) AS total, "
                        + "SUM(analysis_status = 'SUCCESS') AS success_count, SUM(analysis_status = 'FALLBACK') AS fallback_count, "
                        + "SUM(analysis_status = 'FAILED') AS failed_count, AVG(duration_ms) AS average_duration_ms "
                        + "FROM content_analysis a JOIN raw_public_opinion r ON r.id = a.content_id "
                        + "WHERE a.analysis_key = ? AND r.is_simulated = 1 AND r.data_version = ?",
                AgentAnalysisVersion.KEY, dataVersion);
        LOGGER.info("llm_content_analysis_summary dataVersion={} total={} success={} fallback={} failed={} averageDurationMs={}",
                dataVersion, summary.get("total"), summary.get("success_count"), summary.get("fallback_count"),
                summary.get("failed_count"), summary.get("average_duration_ms"));
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return null;
        return value.substring(0, Math.min(value.length(), maxLength));
    }

    private Throwable rootCause(Throwable exception) {
        Throwable current = exception;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private String sqlState(Throwable exception) {
        SQLException sql = findSqlException(exception);
        return sql == null ? "-" : sql.getSQLState();
    }

    private int sqlErrorCode(Throwable exception) {
        SQLException sql = findSqlException(exception);
        return sql == null ? 0 : sql.getErrorCode();
    }

    private SQLException findSqlException(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof SQLException sql) return sql;
            current = current.getCause();
        }
        return null;
    }

    private String safeFailureDetail(Throwable exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) return "-";
        return truncate(message.replaceAll("[\\r\\n\\t]", " "), 320);
    }

    private record AgentContentContext(
            long contentId,
            AnalysisAgentRequest request,
            long previousEngagement,
            boolean crossPlatformSignal
    ) {
    }
}
