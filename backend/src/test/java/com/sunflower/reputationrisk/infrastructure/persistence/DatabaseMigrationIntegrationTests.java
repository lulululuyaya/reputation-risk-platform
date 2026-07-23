package com.sunflower.reputationrisk.infrastructure.persistence;

import com.sunflower.reputationrisk.businessfoundation.BusinessFoundationQueryService;
import com.sunflower.reputationrisk.businessfoundation.api.IssueRouteResponse;
import com.sunflower.reputationrisk.analysis.integration.AnalysisOrchestrator;
import com.sunflower.reputationrisk.analysis.rule.RuleAnalysisService;
import com.sunflower.reputationrisk.event.aggregation.EventAggregationExecution;
import com.sunflower.reputationrisk.event.aggregation.EventAggregationProperties;
import com.sunflower.reputationrisk.event.aggregation.EventAggregationService;
import com.sunflower.reputationrisk.event.risk.EventRiskAssessmentService;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.PublicOpinionEvent;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.SourcePlatform;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.PublicOpinionEventMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.SourcePlatformMapper;
import com.sunflower.reputationrisk.mock.importer.MockDataImportResult;
import com.sunflower.reputationrisk.mock.importer.MockDataImportService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("database")
@ActiveProfiles({"mock-local", "db-it"})
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_DATABASE_INTEGRATION_TESTS", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_IT_URL", matches = ".*reputation_risk_it.*")
class DatabaseMigrationIntegrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SourcePlatformMapper sourcePlatformMapper;

    @Autowired
    private PublicOpinionEventMapper publicOpinionEventMapper;

    @Autowired
    private BusinessFoundationQueryService businessFoundationQueryService;

    @Autowired
    private MockDataImportService mockDataImportService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RuleAnalysisService ruleAnalysisService;

    @Autowired
    private AnalysisOrchestrator analysisOrchestrator;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EventAggregationService eventAggregationService;

    @Autowired
    private EventAggregationProperties eventAggregationProperties;

    @Autowired
    private EventRiskAssessmentService eventRiskAssessmentService;

    @BeforeEach
    void onlyRunsAgainstTheDedicatedTestSchema() {
        assertThat(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("reputation_risk_it");
    }

    @Test
    void flywayCreatesCoreSchemaAndSeedsBusinessFoundation() {
        Integer historyTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'",
                Integer.class);
        Integer coreTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name IN ('source_platform', 'publisher_account', 'raw_public_opinion', "
                        + "'public_opinion_comment', 'metric_snapshot', 'public_opinion_event', "
                        + "'event_content_relation', 'content_analysis')",
                Integer.class);
        Integer platformCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM source_platform", Integer.class);
        Integer uniqueIndexCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() "
                        + "AND table_name = 'source_platform' AND index_name = 'uk_source_platform_code'",
                Integer.class);
        Integer foundationTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name IN ('organization_unit', 'business_category', 'issue_definition', "
                        + "'issue_department_mapping', 'risk_rule_set', 'risk_level_config', 'risk_trigger_rule')",
                Integer.class);
        Integer enabledOrganizationUnitCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM organization_unit WHERE enabled = 1", Integer.class);
        Integer businessCategoryCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM business_category", Integer.class);
        Integer issueCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM issue_definition WHERE enabled = 1", Integer.class);
        Integer issueCodeDuplicateCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM (SELECT issue_code FROM issue_definition GROUP BY issue_code HAVING COUNT(*) > 1) duplicate_codes",
                Integer.class);
        Integer unitCodeDuplicateCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM (SELECT unit_code FROM organization_unit GROUP BY unit_code HAVING COUNT(*) > 1) duplicate_codes",
                Integer.class);
        Integer aggregationAuditTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name IN ('event_aggregation_run', 'event_aggregation_detail')", Integer.class);

        assertThat(historyTableCount).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT version FROM flyway_schema_history WHERE success = 1 "
                + "ORDER BY installed_rank DESC LIMIT 1", String.class)).isEqualTo("9021");
        assertThat(coreTableCount).isEqualTo(8);
        assertThat(platformCount).isEqualTo(10);
        assertThat(uniqueIndexCount).isEqualTo(1);
        assertThat(foundationTableCount).isEqualTo(7);
        assertThat(enabledOrganizationUnitCount).isZero();
        assertThat(businessCategoryCount).isEqualTo(15);
        assertThat(issueCount).isEqualTo(2);
        assertThat(issueCodeDuplicateCount).isZero();
        assertThat(unitCodeDuplicateCount).isZero();
        assertThat(aggregationAuditTableCount).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'event_risk_assessment'", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name IN ('event_metric_hourly','event_prediction_record')", Integer.class)).isEqualTo(2);

        SourcePlatform weibo = sourcePlatformMapper.findByPlatformCode("WEIBO");
        assertThat(weibo).isNotNull();
        assertThat(weibo.getPlatformName()).isEqualTo("新浪微博");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name IN ('ingestion_batch', 'content_propagation_relation', 'mock_ground_truth')", Integer.class)).isEqualTo(3);
    }

    @Test
    @Transactional
    void masterDataAndEffectiveRiskRulesAreQueryableAndConstrained() throws Exception {
        assertThat(businessFoundationQueryService.findIssueRoute("REPAYMENT_POLICY_DISPUTE")).isEmpty();
        assertThat(businessFoundationQueryService.findCurrentEffectiveRiskRuleSet()).isPresent();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM risk_level_config", Integer.class)).isEqualTo(4);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM risk_trigger_rule WHERE enabled = 1", Integer.class)).isEqualTo(7);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM risk_level_config WHERE min_score = 0 AND max_score = 39", Integer.class)).isEqualTo(1);
        mockMvc.perform(get("/api/v1/admin/business-categories"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(15));
        mockMvc.perform(get("/api/v1/admin/issues"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/v1/admin/risk-rule-sets/active"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ruleSource").value("DEMO_BASELINE"))
                .andExpect(jsonPath("$.levels.length()").value(4));
        mockMvc.perform(get("/api/v1/admin/issues/REPAYMENT_POLICY_DISPUTE/routing"))
                .andExpect(status().isNotFound());

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO business_category (category_code, category_name, enabled, display_order) VALUES ('COLLECTION_METHOD', '重复分类', 1, 999)"))
                .isInstanceOf(Exception.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO issue_department_mapping (issue_id, issue_definition_id, organization_unit_id, mapping_role, relation_type, condition_code, condition_params, condition_media_involved, enabled) "
                        + "SELECT issue.id, issue.id, unit.id, 'CONDITIONAL', 'CONDITIONAL', 'MEDIA_INVOLVED', JSON_OBJECT('unexpected', true), 1, 1 "
                        + "FROM issue_definition issue JOIN organization_unit unit WHERE issue.issue_code = 'REPAYMENT_POLICY_DISPUTE' LIMIT 1"))
                .isInstanceOf(Exception.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO risk_rule_set (rule_set_code, version_no, status, effective_from, change_reason) "
                        + "VALUES ('DEMO_BASELINE_RISK', 2, 'PUBLISHED', '2026-07-21 00:00:00', 'overlap test')"))
                .isInstanceOf(Exception.class);
        assertThat(jdbcTemplate.update(
                "INSERT INTO risk_rule_set (rule_set_code, version_no, status, change_reason) "
                        + "VALUES ('DEMO_BASELINE_RISK', 2, 'DRAFT', 'draft status test')"))
                .isEqualTo(1);
        assertThat(jdbcTemplate.update(
                "INSERT INTO risk_rule_set (rule_set_code, version_no, status, effective_from, effective_to, change_reason) "
                        + "VALUES ('DEMO_BASELINE_RISK', 3, 'EXPIRED', '2025-01-01 00:00:00', '2025-12-31 23:59:59', 'expired status test')"))
                .isEqualTo(1);
    }

    @Test
    @Transactional
    void eventMapperInsertsAndFindsWithinRollbackTransaction() {
        PublicOpinionEvent event = new PublicOpinionEvent();
        event.setEventCode("DB_IT_EVENT");
        event.setEventTitle("数据库迁移验证事件");
        event.setBusinessTopicCode("TEST_TOPIC");
        event.setCurrentRiskLevel("LOW");
        event.setPotentialRiskLevel("LOW");
        event.setPriorityCode("LOW");
        event.setStatusCode("NEW");
        event.setEventStartAt(LocalDateTime.of(2026, 7, 20, 0, 0));
        event.setVersion(0);
        event.setSimulated(true);

        assertThat(publicOpinionEventMapper.insert(event)).isEqualTo(1);
        assertThat(event.getId()).isNotNull();

        PublicOpinionEvent reloaded = publicOpinionEventMapper.findById(event.getId());
        assertThat(reloaded).isNotNull();
        assertThat(reloaded.getEventCode()).isEqualTo("DB_IT_EVENT");
    }

    @Test
    void transactionRollbackLeavesNoPartialWriteAfterDatabaseConstraintFailure() {
        String categoryCode = "DB_IT_TX_ROLLBACK";
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update("INSERT INTO business_category (category_code, category_name, enabled, display_order) "
                    + "VALUES (?, '事务回滚验证', 1, 999)", categoryCode);
            jdbcTemplate.update("INSERT INTO business_category (category_code, category_name, enabled, display_order) "
                    + "VALUES (?, '重复分类', 1, 1000)", categoryCode);
        })).isInstanceOf(Exception.class);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM business_category WHERE category_code = ?", Integer.class, categoryCode))
                .isZero();
    }

    @Test
    @Transactional
    void contentAnalysisAuditSupportsAllTerminalStatusesAndUniqueAnalysisKeys() {
        jdbcTemplate.update("DELETE a FROM content_analysis a JOIN raw_public_opinion r ON r.id = a.content_id "
                + "WHERE r.is_simulated = 1 AND r.data_version = 'SUNFLOWER_MOCK_DATA_V1'");
        mockDataImportService.importFrozenData(Path.of("..", "data", "mock"));
        Long contentId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM raw_public_opinion WHERE is_simulated = 1 "
                + "AND data_version = 'SUNFLOWER_MOCK_DATA_V1'", Long.class);

        insertAuditStatus(contentId, "db-it-success", "SUCCESS", null);
        insertAuditStatus(contentId, "db-it-fallback", "FALLBACK", "NETWORK_ERROR");
        insertAuditStatus(contentId, "db-it-failed", "FAILED", "TransientDataAccessResourceException");

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE content_id = ? "
                + "AND analysis_key IN ('db-it-success', 'db-it-fallback', 'db-it-failed')", Integer.class, contentId)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'db-it-fallback' "
                + "AND analysis_status = 'FALLBACK' AND failure_reason = 'NETWORK_ERROR'", Integer.class)).isEqualTo(1);
        assertThatThrownBy(() -> insertAuditStatus(contentId, "db-it-success", "SUCCESS", null)).isInstanceOf(Exception.class);
    }

    @Test
    void importsFrozenDataTwicePreservesSentinelAndServesAllMockEndpoints() throws Exception {
        jdbcTemplate.update("DELETE a FROM content_analysis a JOIN raw_public_opinion r ON r.id = a.content_id "
                + "WHERE r.is_simulated = 1 AND r.data_version = 'SUNFLOWER_MOCK_DATA_V1'");
        Long platformId = jdbcTemplate.queryForObject("SELECT id FROM source_platform WHERE platform_code = 'WEIBO'", Long.class);
        jdbcTemplate.update("INSERT INTO publisher_account (platform_id, source_account_id, display_name, publisher_type_code, verified, follower_count, is_simulated) "
                + "VALUES (?, 'NON_MOCK_SENTINEL_ACCOUNT', 'sentinel', 'GENERAL_USER', 0, 0, 0) "
                + "ON DUPLICATE KEY UPDATE display_name = VALUES(display_name), is_simulated = 0", platformId);
        Long publisherId = jdbcTemplate.queryForObject("SELECT id FROM publisher_account WHERE source_account_id = 'NON_MOCK_SENTINEL_ACCOUNT'", Long.class);
        jdbcTemplate.update("INSERT INTO raw_public_opinion (platform_id, publisher_id, source_content_id, content_type_code, content_text, "
                + "media_type_code, published_at, is_simulated, data_version) VALUES (?, ?, 'NON_MOCK_SENTINEL_CONTENT', 'USER_POST', "
                + "'sentinel', 'TEXT', '2026-07-20 00:00:00', 0, 'SENTINEL_V1') "
                + "ON DUPLICATE KEY UPDATE publisher_id = VALUES(publisher_id), content_text = VALUES(content_text), "
                + "is_simulated = 0, data_version = 'SENTINEL_V1'", platformId, publisherId);

        MockDataImportResult first = mockDataImportService.importFrozenData(Path.of("..", "data", "mock"));
        MockDataImportResult second = mockDataImportService.importFrozenData(Path.of("..", "data", "mock"));

        assertThat(first.importedRecordCount()).isEqualTo(6335);
        assertThat(second.tableCounts()).isEqualTo(first.tableCounts());
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM ingestion_batch WHERE batch_code = 'SUNFLOWER_MOCK_DATA_V1'", String.class))
                .isEqualTo("SUCCESS");
        assertThat(jdbcTemplate.queryForObject("SELECT imported_record_count FROM ingestion_batch WHERE batch_code = 'SUNFLOWER_MOCK_DATA_V1'", Integer.class))
                .isEqualTo(6335);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM raw_public_opinion WHERE source_content_id = 'NON_MOCK_SENTINEL_CONTENT' "
                + "AND is_simulated = 0", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM publisher_account WHERE source_account_id = 'NON_MOCK_SENTINEL_ACCOUNT' "
                + "AND is_simulated = 0", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis", Integer.class)).isZero();

        Long opinionId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM raw_public_opinion WHERE is_simulated = 1 "
                + "AND data_version = 'SUNFLOWER_MOCK_DATA_V1'", Long.class);
        Long eventId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM public_opinion_event WHERE is_simulated = 1 "
                + "AND event_code LIKE '%SUNFLOWER_MOCK_DATA_V1%'", Long.class);

        mockMvc.perform(get("/api/v1/mock/opinions").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(600));
        mockMvc.perform(get("/api/v1/mock/opinions/{id}", opinionId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.groundTruth").exists());
        mockMvc.perform(get("/api/v1/mock/opinions/{id}/comments", opinionId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mock/opinions/{id}/metrics", opinionId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mock/events").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(24));
        mockMvc.perform(get("/api/v1/mock/events/{id}", eventId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.event.eventCode").exists());
    }

    @Test
    void ruleAndFallbackLlmAnalysisPersistSeparatelyAndRemainIdempotent() {
        jdbcTemplate.update("DELETE a FROM content_analysis a JOIN raw_public_opinion r ON r.id = a.content_id "
                + "WHERE r.is_simulated = 1 AND r.data_version = 'SUNFLOWER_MOCK_DATA_V1'");
        mockDataImportService.importFrozenData(Path.of("..", "data", "mock"));

        assertThat(ruleAnalysisService.analyzeBatch("SUNFLOWER_MOCK_DATA_V1")).isEqualTo(600);
        assertThat(analysisOrchestrator.analyzeBatch("SUNFLOWER_MOCK_DATA_V1")).isEqualTo(600);
        assertThat(analysisOrchestrator.analyzeBatch("SUNFLOWER_MOCK_DATA_V1")).isEqualTo(600);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'rule-analysis-v1'", Integer.class))
                .isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1'", Integer.class))
                .isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM (SELECT content_id FROM content_analysis "
                + "WHERE analysis_key IN ('rule-analysis-v1', 'llm-analysis-v1') GROUP BY content_id HAVING COUNT(*) = 2) paired", Integer.class))
                .isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'rule-analysis-v1' "
                + "AND analysis_source_code = 'RULE'", Integer.class)).isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1' "
                + "AND analysis_source_code = 'MODEL'", Integer.class)).isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1' "
                + "AND analysis_status = 'FALLBACK' AND failure_reason IS NOT NULL", Integer.class)).isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1' "
                + "AND JSON_EXTRACT(result_json, '$.isRelevant') = false AND JSON_EXTRACT(result_json, '$.riskTypeCodes') IS NOT NULL", Integer.class)).isEqualTo(600);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1' "
                + "AND issue_code IS NOT NULL", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM content_analysis WHERE analysis_key = 'llm-analysis-v1' "
                + "AND (current_risk_score IS NOT NULL OR potential_risk_score IS NOT NULL OR risk_level_code <> 'UNCLASSIFIED')", Integer.class))
                .isZero();
    }

    @Test
    @Transactional
    void ruleEventAggregationPersistsPrimaryRelationsAndIsIdempotent(@TempDir Path tempDir) throws Exception {
        List<Long> contentIds = createM3AggregationFixture();
        Path manifest = tempDir.resolve("m3-aggregation-fixture.csv");
        Files.writeString(manifest, "content_id\n" + contentIds.get(0) + "\n" + contentIds.get(1) + "\n", StandardCharsets.UTF_8);

        String frozenManifest = eventAggregationProperties.getDemoManifest();
        try {
            // Test-only manifest: the production M3-A manifest stays frozen and is never rewritten.
            eventAggregationProperties.setDemoManifest(manifest.toString());
            EventAggregationExecution first = eventAggregationService.aggregate();
            EventAggregationExecution second = eventAggregationService.aggregate();

            assertThat(first.inputCount()).isEqualTo(2);
        assertThat(first.validAnalysisCount()).isEqualTo(2);
        assertThat(first.aggregatedCount()).isEqualTo(2);
            assertThat(first.skippedCount()).isZero();
        assertThat(second.eventCount()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM public_opinion_event WHERE aggregation_key = 'rule-event-cluster-v1'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_content_relation WHERE aggregation_key = 'rule-event-cluster-v1' "
                + "AND relation_type_code = 'PRIMARY_CONTENT' AND is_primary = 1", Integer.class)).isEqualTo(2);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_aggregation_detail detail "
                    + "JOIN event_aggregation_run run ON run.id = detail.run_id "
                    + "WHERE run.aggregation_key = 'rule-event-cluster-v1' AND detail.process_status = 'SKIPPED'", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM public_opinion_event WHERE aggregation_key = 'rule-event-cluster-v1' "
                + "AND JSON_LENGTH(JSON_EXTRACT(aggregation_basis, '$.memberContentIds')) = 2", Integer.class)).isEqualTo(1);

        Long eventId = jdbcTemplate.queryForObject("SELECT id FROM public_opinion_event WHERE aggregation_key = 'rule-event-cluster-v1'", Long.class);
        LocalDateTime riskAssessmentTime = LocalDateTime.of(2026, 7, 21, 12, 0);
        jdbcTemplate.update("INSERT INTO metric_snapshot (content_id, snapshot_at, like_count, favorite_count, comment_count, repost_count, share_count, view_count, is_simulated, data_version) "
                + "VALUES (?, '2026-07-20 11:00:00', 10, 0, 0, 0, 0, 0, 1, 'SUNFLOWER_MOCK_DATA_V1')", contentIds.get(0));
        jdbcTemplate.update("INSERT INTO metric_snapshot (content_id, snapshot_at, like_count, favorite_count, comment_count, repost_count, share_count, view_count, is_simulated, data_version) "
                + "VALUES (?, '2026-07-20 11:00:00', 5, 0, 0, 0, 0, 0, 1, 'SUNFLOWER_MOCK_DATA_V1')", contentIds.get(1));
        assertThat(eventRiskAssessmentService.assessEvent(eventId, riskAssessmentTime, true).status())
                .isEqualTo(EventRiskAssessmentService.Status.DRY_RUN);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_risk_assessment WHERE event_id = ?", Integer.class, eventId)).isZero();
        assertThat(eventRiskAssessmentService.assessEvent(eventId, riskAssessmentTime, false).status())
                .isEqualTo(EventRiskAssessmentService.Status.CREATED);
        assertThat(eventRiskAssessmentService.assessEvent(eventId, riskAssessmentTime, false).status())
                .isEqualTo(EventRiskAssessmentService.Status.ALREADY_EXISTS);
        jdbcTemplate.update("INSERT INTO metric_snapshot (content_id, snapshot_at, like_count, favorite_count, comment_count, repost_count, share_count, view_count, is_simulated, data_version) "
                + "VALUES (?, '2026-07-20 12:00:00', 30, 0, 0, 0, 0, 0, 1, 'SUNFLOWER_MOCK_DATA_V1')", contentIds.get(0));
        assertThat(eventRiskAssessmentService.assessEvent(eventId, riskAssessmentTime, false).status())
                .isEqualTo(EventRiskAssessmentService.Status.CREATED);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_risk_assessment WHERE event_id = ?", Integer.class, eventId)).isEqualTo(2);
        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].contentCount").value(2))
                .andExpect(jsonPath("$.data.items[0].primaryDepartment").value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(get("/api/v1/events/{eventId}", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aggregationRuleVersion").value("rule-event-cluster-v1"))
                .andExpect(jsonPath("$.data.groundTruth").doesNotExist());
        mockMvc.perform(get("/api/v1/events/{eventId}/contents", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page.totalCount").value(2))
                    .andExpect(jsonPath("$.data.items[*].contentId", org.hamcrest.Matchers.containsInAnyOrder(
                            Math.toIntExact(contentIds.get(0)), Math.toIntExact(contentIds.get(1)))))
                .andExpect(jsonPath("$.data.items[*].relationType", org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("PRIMARY_CONTENT"))));
        } finally {
            eventAggregationProperties.setDemoManifest(frozenManifest);
        }
    }

    private void insertAuditStatus(Long contentId, String analysisKey, String status, String failureReason) {
        jdbcTemplate.update("INSERT INTO content_analysis (content_id, analysis_version, analysis_key, relevance_code, "
                        + "content_category_code, sentiment_code, business_topic_code, risk_level_code, "
                        + "potential_risk_level_code, confidence, analysis_source_code, result_json, analyzed_at, "
                        + "analysis_status, failure_reason, attempt_count, duration_ms) "
                        + "VALUES (?, 1, ?, 'IRRELEVANT', 'UNKNOWN', 'NEUTRAL', 'UNCLASSIFIED', 'UNCLASSIFIED', "
                        + "'UNCLASSIFIED', 0.5000, 'MODEL', JSON_OBJECT(), CURRENT_TIMESTAMP(3), ?, ?, 1, 0)",
                contentId, analysisKey, status, failureReason);
    }

    private void insertM3Success(Long contentId) {
        jdbcTemplate.update("INSERT INTO content_analysis (content_id, analysis_version, analysis_key, relevance_code, content_category_code, "
                        + "sentiment_code, business_topic_code, business_category_code, issue_code, risk_level_code, potential_risk_level_code, "
                        + "confidence, analysis_source_code, result_json, analyzed_at, analysis_status, attempt_count, duration_ms) "
                        + "VALUES (?, 1, 'llm-analysis-v1', 'RELEVANT', 'USER_POST', 'NEGATIVE', 'INTEREST_FEE', 'INTEREST_FEE', "
                        + "'INTEREST_FEE_DISPUTE', 'MEDIUM', 'HIGH', 0.9000, 'MODEL', JSON_OBJECT('coreAppeal', '年费规则争议'), "
                + "CURRENT_TIMESTAMP(3), 'SUCCESS', 1, 1)", contentId);
    }

    private List<Long> createM3AggregationFixture() {
        Long platformId = jdbcTemplate.queryForObject("SELECT id FROM source_platform WHERE platform_code = 'WEIBO'", Long.class);
        String fixtureKey = "DB_IT_M3_" + UUID.randomUUID();
        String accountSourceId = fixtureKey + "_ACCOUNT";
        jdbcTemplate.update("INSERT INTO publisher_account (platform_id, source_account_id, display_name, publisher_type_code, verified, "
                        + "follower_count, is_simulated, data_version) VALUES (?, ?, 'M3 aggregation fixture', 'GENERAL_USER', 0, 100, 1, "
                        + "'SUNFLOWER_MOCK_DATA_V1')",
                platformId, accountSourceId);
        Long publisherId = jdbcTemplate.queryForObject("SELECT id FROM publisher_account WHERE platform_id = ? AND source_account_id = ?",
                Long.class, platformId, accountSourceId);

        String firstSourceContentId = fixtureKey + "_CONTENT_A";
        String secondSourceContentId = fixtureKey + "_CONTENT_B";
        insertM3FixtureOpinion(platformId, publisherId, firstSourceContentId, "2026-07-20 10:00:00");
        insertM3FixtureOpinion(platformId, publisherId, secondSourceContentId, "2026-07-20 10:05:00");
        Long firstContentId = findOpinionId(platformId, firstSourceContentId);
        Long secondContentId = findOpinionId(platformId, secondSourceContentId);
        insertM3Success(firstContentId);
        insertM3Success(secondContentId);
        return List.of(firstContentId, secondContentId);
    }

    private void insertM3FixtureOpinion(Long platformId, Long publisherId, String sourceContentId, String publishedAt) {
        jdbcTemplate.update("INSERT INTO raw_public_opinion (platform_id, publisher_id, source_content_id, content_type_code, title, content_text, "
                        + "media_type_code, published_at, is_simulated, data_version) VALUES (?, ?, ?, 'USER_POST', '征信记录争议', "
                        + "'征信记录展示与还款记录存在差异，需要尽快核验并给出处理说明。', 'TEXT', ?, 1, 'SUNFLOWER_MOCK_DATA_V1')",
                platformId, publisherId, sourceContentId, LocalDateTime.parse(publishedAt.replace(' ', 'T')));
    }

    private Long findOpinionId(Long platformId, String sourceContentId) {
        return jdbcTemplate.queryForObject("SELECT id FROM raw_public_opinion WHERE platform_id = ? AND source_content_id = ?",
                Long.class, platformId, sourceContentId);
    }
}
