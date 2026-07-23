package com.sunflower.reputationrisk.mock.importer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.demo.workflow.WorkOrderStatusAdapter;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Imports only the immutable V3 local demonstration data into an explicitly configured mock-local database. */
@Service
@Profile("mock-local")
public class MockDataImportService {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss[.SSS]");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDateTime DEMO_CHAIN_TIME = LocalDateTime.of(2026, 7, 23, 10, 0);
    private static final List<HighValueEvent> HIGH_VALUE_EVENTS = List.of(
            new HighValueEvent("EVT-0215NY607ZWV5", "INTEREST_FEE", "TRADING_ASSET_RISK", "REVIEW_PENDING", "ROUTED", "ASSIGNED"),
            new HighValueEvent("EVT-0215NY607ZWV6", "INSTALLMENT_PRODUCT", "CUSTOMER_OPERATIONS", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWV7", "COLLECTION_METHOD", "TRADING_ASSET_RISK", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWV8", "CREDIT_REPORT_DISPUTE", "CREDIT_RISK", "REVIEW_PENDING", "ROUTED", "ASSIGNED"),
            new HighValueEvent("EVT-0215NY607ZWV9", "ACCOUNT_SECURITY", "OPERATIONS", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWVA", "REPAYMENT_CHANNEL_FAILURE", "OPERATIONS", "REVIEW_PENDING", "CLOSED", "COMPLETED"),
            new HighValueEvent("EVT-0215NY607ZWVB", "REPAYMENT_CHANNEL_FAILURE", "OPERATIONS", "REVIEW_PENDING", "OBSERVING", "COMPLETED"),
            new HighValueEvent("EVT-0215NY607ZWVC", "CARD_MARKETING", "MARKETING_PROMOTION", "REVIEW_PENDING", "ROUTED", "ASSIGNED"),
            new HighValueEvent("EVT-0215NY607ZWVE", "CREDIT_REPORT_DISPUTE", "CREDIT_RISK", "REVIEW_PENDING", "PROCESSING", "ACCEPTED"),
            new HighValueEvent("EVT-0215NY607ZWVF", "DATA_LEAK", "CUSTOMER_SERVICE", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWVG", "CARD_MARKETING", "MARKETING_PROMOTION", "REVIEW_PENDING", "ROUTED", "ASSIGNED"),
            new HighValueEvent("EVT-0215NY607ZWVH", "ACCOUNT_SECURITY", "OPERATIONS", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWVP", "INTEREST_FEE", "TRADING_ASSET_RISK", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS"),
            new HighValueEvent("EVT-0215NY607ZWVQ", "ACCOUNT_SECURITY", "CUSTOMER_SERVICE", "REVIEW_PENDING", "OBSERVING", "COMPLETED"),
            new HighValueEvent("EVT-0215NY607ZWVR", "DATA_LEAK", "CUSTOMER_SERVICE", "REVIEW_PENDING", "ROUTED", "ASSIGNED"),
            new HighValueEvent("EVT-0215NY607ZWVT", "ACCOUNT_SECURITY", "OPERATIONS", "REVIEW_PENDING", "PROCESSING", "IN_PROGRESS")
    );
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final MockManifestValidator validator;
    private final DistributedIdGenerator idGenerator;
    private final MockTrendSeriesGenerator trendSeriesGenerator;

    @Autowired
    public MockDataImportService(JdbcTemplate jdbc, TransactionTemplate transactions, DistributedIdGenerator idGenerator) {
        this(jdbc, transactions, new MockManifestValidator(), idGenerator);
    }

    MockDataImportService(JdbcTemplate jdbc, TransactionTemplate transactions, MockManifestValidator validator,
                          DistributedIdGenerator idGenerator) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.validator = validator;
        this.idGenerator = idGenerator;
        this.trendSeriesGenerator = new MockTrendSeriesGenerator(jdbc, idGenerator);
    }

    public MockDataImportResult importFrozenData(Path directory) {
        ValidatedMockData data = validator.validate(directory);
        markRunning(data);
        try {
            MockDataImportResult result = transactions.execute(status -> importInTransaction(data));
            if (result == null) throw new IllegalStateException("Mock import transaction produced no result");
            return result;
        } catch (RuntimeException exception) {
            markFailed(data, exception);
            throw exception;
        }
    }

    /**
     * Local-development-only reset of simulated records. It refuses a different
     * database, a root connection, or a database that contains non-simulated
     * records in the import-owned business tables.
     */
    public void resetAllSimulatedData() {
        String database = jdbc.queryForObject("SELECT DATABASE()", String.class);
        String currentUser = jdbc.queryForObject("SELECT CURRENT_USER()", String.class);
        if (!"reputation_risk_dev".equals(database)) {
            throw new IllegalStateException("Simulated-data reset is limited to reputation_risk_dev");
        }
        if (currentUser == null || currentUser.toLowerCase(java.util.Locale.ROOT).startsWith("root@")) {
            throw new IllegalStateException("Simulated-data reset must not use root");
        }
        verifyNoNonSimulatedBusinessData();
        transactions.executeWithoutResult(status -> {
            clearDemoWorkflowForSimulatedEvents();
            jdbc.update("DELETE prediction FROM event_prediction_record prediction JOIN public_opinion_event event ON event.id=prediction.event_id WHERE event.is_simulated=1");
            jdbc.update("DELETE hourly FROM event_metric_hourly hourly JOIN public_opinion_event event ON event.id=hourly.event_id WHERE event.is_simulated=1");
            jdbc.update("DELETE assessment FROM event_risk_assessment assessment JOIN public_opinion_event event "
                    + "ON event.id = assessment.event_id WHERE event.is_simulated = 1");
            jdbc.update("DELETE detail FROM event_aggregation_detail detail LEFT JOIN raw_public_opinion opinion "
                    + "ON opinion.id = detail.content_id LEFT JOIN public_opinion_event event ON event.id = detail.event_id "
                    + "WHERE opinion.is_simulated = 1 OR event.is_simulated = 1");
            jdbc.update("DELETE audit FROM event_semantic_match_audit audit LEFT JOIN public_opinion_event event ON event.id=audit.event_id "
                    + "LEFT JOIN raw_public_opinion candidate ON candidate.id=audit.candidate_content_id "
                    + "LEFT JOIN raw_public_opinion matched ON matched.id=audit.matched_content_id "
                    + "WHERE event.is_simulated=1 OR candidate.is_simulated=1 OR matched.is_simulated=1");
            jdbc.update("DELETE run FROM event_aggregation_run run LEFT JOIN event_aggregation_detail detail ON detail.run_id = run.id "
                    + "WHERE detail.id IS NULL AND run.manifest_path LIKE '%data/mock%'");
            jdbc.update("DELETE FROM mock_ground_truth WHERE is_simulated = 1");
            jdbc.update("DELETE embedding FROM event_content_embedding embedding JOIN raw_public_opinion opinion ON opinion.id=embedding.content_id WHERE opinion.is_simulated=1");
            jdbc.update("DELETE analysis FROM content_analysis analysis JOIN raw_public_opinion opinion ON opinion.id = analysis.content_id "
                    + "WHERE opinion.is_simulated = 1");
            jdbc.update("DELETE FROM content_propagation_relation WHERE is_simulated = 1");
            jdbc.update("DELETE FROM event_content_relation WHERE is_simulated = 1");
            jdbc.update("DELETE FROM metric_snapshot WHERE is_simulated = 1");
            jdbc.update("DELETE FROM public_opinion_comment WHERE is_simulated = 1 AND comment_level = 2");
            jdbc.update("DELETE FROM public_opinion_comment WHERE is_simulated = 1 AND comment_level = 1");
            jdbc.update("DELETE FROM raw_public_opinion WHERE is_simulated = 1");
            jdbc.update("DELETE FROM public_opinion_event WHERE is_simulated = 1");
            jdbc.update("DELETE FROM publisher_account WHERE is_simulated = 1");
            jdbc.update("DELETE FROM ingestion_batch WHERE batch_type = 'MOCK_DATA'");
        });
    }

    private void verifyNoNonSimulatedBusinessData() {
        String[] tables = {"publisher_account", "raw_public_opinion", "public_opinion_comment", "metric_snapshot",
                "public_opinion_event", "event_content_relation", "content_propagation_relation"};
        for (String table : tables) {
            Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE is_simulated = 0", Integer.class);
            if (count != null && count > 0) {
                throw new IllegalStateException("Refusing reset: " + table + " contains non-simulated business data");
            }
        }
    }

    private MockDataImportResult importInTransaction(ValidatedMockData data) {
        trendSeriesGenerator.clearGeneratedSeries();
        clearCurrentBatch(data);
        Map<String, Long> platformIds = loadPlatformIds(data);
        Map<String, Long> accountIds = importAccounts(data.rows("source_account.csv"), platformIds, data.batchCode());
        Map<String, Long> contentIds = importOpinions(data.rows("raw_public_opinion.csv"), platformIds, accountIds, data.batchCode());
        importComments(data.rows("public_opinion_comment.csv"), platformIds, accountIds, contentIds, data.batchCode());
        importMetricSnapshots(data.rows("metric_snapshot.csv"), contentIds, data.batchCode());
        Map<String, Long> eventIds = importEvents(data.rows("public_opinion_event.csv"), data.batchCode());
        importEventRelations(data.rows("event_content_relation.csv"), eventIds, contentIds, data.batchCode());
        importPropagationRelations(data.rows("content_propagation_relation.csv"), contentIds, data.batchCode());
        importGroundTruth(data.rows("simulation_ground_truth.csv"), contentIds, eventIds, data.batchCode());
        int trendSnapshotCount = trendSeriesGenerator.generate();
        seedHighValueEventChains(data.batchCode());

        Map<String, Integer> counts = expectedCounts(data);
        verifyImportedCounts(data.batchCode(), counts);
        verifyImportedSemantics(data.batchCode());
        verifyHighValueEventChains(data.batchCode());
        verifyNoBusinessTextMarkers(data.batchCode());
        counts.put("trend_metric_snapshot", trendSnapshotCount);
        int importedCount = counts.values().stream().mapToInt(Integer::intValue).sum();
        jdbc.update("UPDATE ingestion_batch SET status = 'SUCCESS', imported_record_count = ?, failed_record_count = 0, "
                        + "completed_at = CURRENT_TIMESTAMP(3), error_message = NULL WHERE batch_code = ?",
                importedCount, data.batchCode());
        return new MockDataImportResult(data.batchCode(), data.manifestSha256(), Map.copyOf(counts), importedCount);
    }

    private void markRunning(ValidatedMockData data) {
        int sourceRecordCount = data.rows("raw_public_opinion.csv").size();
        long id = idGenerator.nextId();
        jdbc.update("INSERT INTO ingestion_batch (id, public_id, batch_code, batch_type, status, manifest_sha256, source_record_count, "
                        + "imported_record_count, failed_record_count, started_at, completed_at, error_message) "
                        + "VALUES (?, ?, ?, 'MOCK_DATA', 'RUNNING', ?, ?, 0, 0, CURRENT_TIMESTAMP(3), NULL, NULL) "
                        + "ON DUPLICATE KEY UPDATE batch_type = VALUES(batch_type), status = 'RUNNING', "
                        + "manifest_sha256 = VALUES(manifest_sha256), source_record_count = VALUES(source_record_count), "
                        + "imported_record_count = 0, failed_record_count = 0, started_at = CURRENT_TIMESTAMP(3), "
                        + "completed_at = NULL, error_message = NULL",
                id, PublicIdCodec.encode("ING", null, id), data.batchCode(), data.manifestSha256(), sourceRecordCount);
    }

    private void markFailed(ValidatedMockData data, RuntimeException exception) {
        String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        jdbc.update("UPDATE ingestion_batch SET status = 'FAILED', failed_record_count = 1, completed_at = CURRENT_TIMESTAMP(3), "
                        + "error_message = ? WHERE batch_code = ?",
                message.substring(0, Math.min(message.length(), 2048)), data.batchCode());
    }

    private void clearCurrentBatch(ValidatedMockData data) {
        String version = data.batchCode();

        clearDemoWorkflowForVersion(version);
        jdbc.update("DELETE prediction FROM event_prediction_record prediction JOIN public_opinion_event event "
                + "ON event.id=prediction.event_id WHERE event.is_simulated=1 AND event.data_version=?", version);
        jdbc.update("DELETE hourly FROM event_metric_hourly hourly JOIN public_opinion_event event "
                + "ON event.id=hourly.event_id WHERE event.is_simulated=1 AND event.data_version=?", version);
        jdbc.update("DELETE assessment FROM event_risk_assessment assessment JOIN public_opinion_event event "
                        + "ON event.id=assessment.event_id WHERE event.is_simulated=1 AND event.data_version=?", version);
        jdbc.update("DELETE detail FROM event_aggregation_detail detail LEFT JOIN raw_public_opinion opinion ON opinion.id=detail.content_id "
                        + "LEFT JOIN public_opinion_event event ON event.id=detail.event_id WHERE opinion.data_version=? OR event.data_version=?", version, version);
        jdbc.update("DELETE audit FROM event_semantic_match_audit audit LEFT JOIN public_opinion_event event ON event.id=audit.event_id "
                        + "LEFT JOIN raw_public_opinion candidate ON candidate.id=audit.candidate_content_id LEFT JOIN raw_public_opinion matched ON matched.id=audit.matched_content_id "
                        + "WHERE event.data_version=? OR candidate.data_version=? OR matched.data_version=?", version, version, version);
        jdbc.update("DELETE FROM mock_ground_truth WHERE is_simulated = 1 AND data_version = ?", version);
        jdbc.update("DELETE embedding FROM event_content_embedding embedding JOIN raw_public_opinion opinion ON opinion.id=embedding.content_id WHERE opinion.is_simulated=1 AND opinion.data_version=?", version);
        jdbc.update("DELETE analysis FROM content_analysis analysis JOIN raw_public_opinion opinion "
                        + "ON opinion.id = analysis.content_id WHERE opinion.is_simulated = 1 AND opinion.data_version = ?", version);
        jdbc.update("DELETE FROM content_propagation_relation WHERE is_simulated = 1 AND data_version = ?", version);
        jdbc.update("DELETE FROM event_content_relation WHERE is_simulated = 1 AND data_version = ?", version);
        jdbc.update("DELETE FROM metric_snapshot WHERE is_simulated = 1 AND data_version = ?", version);
        // The comment table has RESTRICT self-references.  V1 has exactly two
        // levels, so delete replies before their root comments.
        jdbc.update("DELETE FROM public_opinion_comment WHERE is_simulated = 1 AND data_version = ? AND comment_level = 2", version);
        jdbc.update("DELETE FROM public_opinion_comment WHERE is_simulated = 1 AND data_version = ? AND comment_level = 1", version);
        jdbc.update("DELETE FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ?", version);
        jdbc.update("DELETE FROM public_opinion_event WHERE is_simulated = 1 AND data_version = ?", version);
        jdbc.update("DELETE FROM publisher_account WHERE is_simulated = 1 AND data_version = ?", version);
    }

    private Map<String, Long> loadPlatformIds(ValidatedMockData data) {
        Map<String, Long> platformIds = new HashMap<>();
        for (Map<String, String> row : data.rows("source_platform.csv")) {
            Long id = jdbc.query("SELECT id FROM source_platform WHERE platform_code = ? AND platform_name = ? "
                            + "AND platform_nature_code = ? AND enabled = ?", resultSet -> resultSet.next() ? resultSet.getLong(1) : null,
                    row.get("platform_code"), row.get("platform_name"), row.get("platform_nature_code"), integer(row, "enabled"));
            if (id == null) {
                throw new MockDataValidationException("Flyway platform dictionary does not match " + row.get("platform_code"));
            }
            platformIds.put(row.get("platform_code"), id);
        }
        if (platformIds.size() != 10) throw new MockDataValidationException("Expected the 10 Flyway source platforms");
        return platformIds;
    }

    private Map<String, Long> importAccounts(List<Map<String, String>> rows, Map<String, Long> platformIds, String dataVersion) {
        Map<String, Long> ids = new HashMap<>();
        for (Map<String, String> row : rows) {
            Long platformId = required(platformIds, row.get("platform_code"), "platform");
            long id = id(row, "publisher_id");
            jdbc.update("INSERT INTO publisher_account (id, public_id, platform_id, source_account_id, display_name, publisher_type_code, verified, "
                            + "follower_count, profile_url, is_simulated, data_version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)",
                    id, row.get("publisher_id"), platformId, row.get("source_account_id"), row.get("display_name"), row.get("publisher_type_code"),
                    integer(row, "verified"), longValue(row, "follower_count"), nullable(row, "profile_url"), dataVersion);
            ids.put(key(row.get("platform_code"), row.get("publisher_id")), id);
        }
        return ids;
    }

    private Map<String, Long> importOpinions(List<Map<String, String>> rows, Map<String, Long> platformIds,
                                              Map<String, Long> accountIds, String dataVersion) {
        Map<String, Long> ids = new HashMap<>();
        for (Map<String, String> row : rows) {
            Long platformId = required(platformIds, row.get("platform_code"), "platform");
            Long publisherId = required(accountIds, key(row.get("platform_code"), row.get("publisher_id")), "publisher");
            long id = id(row, "content_id");
            jdbc.update("INSERT INTO raw_public_opinion (id, public_id, platform_id, publisher_id, source_content_id, content_type_code, title, "
                            + "content_text, cleaned_text, source_url, media_type_code, media_resources, published_at, collected_at, "
                            + "raw_payload, is_simulated, data_version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, 'TEXT', NULL, ?, ?, ?, 1, ?)",
                    id, row.get("content_id"), platformId, publisherId, row.get("source_content_id"), row.get("content_type_code"), nullable(row, "title"),
                    row.get("content_text"), nullable(row, "source_url"), timestamp(row, "published_at"), timestamp(row, "collected_at"),
                    nullable(row, "raw_payload"), dataVersion);
            ids.put(row.get("content_id"), id);
        }
        return ids;
    }

    private void importComments(List<Map<String, String>> rows, Map<String, Long> platformIds, Map<String, Long> accountIds,
                                Map<String, Long> contentIds, String dataVersion) {
        Map<String, Long> commentIds = new HashMap<>();
        for (int level : List.of(1, 2)) {
            for (Map<String, String> row : rows) {
                boolean reply = !row.get("parent_comment_id").isBlank();
                if ((level == 1) != !reply) continue;
                Long platformId = required(platformIds, row.get("platform_code"), "comment platform");
                Long contentId = required(contentIds, row.get("content_id"), "comment content");
                Long publisherId = required(accountIds, key(row.get("platform_code"), row.get("publisher_id")), "comment publisher");
                Long parentId = reply ? required(commentIds, row.get("parent_comment_id"), "comment parent") : null;
                Long rootId = reply ? required(commentIds, row.get("root_comment_id"), "comment root") : null;
                long id = id(row, "comment_id");
                jdbc.update("INSERT INTO public_opinion_comment (id, public_id, platform_id, content_id, publisher_id, source_comment_id, "
                                + "parent_comment_id, root_comment_id, comment_level, comment_text, published_at, collected_at, is_simulated, data_version) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 1, ?)",
                        id, row.get("comment_id"), platformId, contentId, publisherId, row.get("source_comment_id"), parentId, rootId, level,
                        row.get("comment_text"), timestamp(row, "published_at"), dataVersion);
                commentIds.put(row.get("comment_id"), id);
            }
        }
    }

    private void importMetricSnapshots(List<Map<String, String>> rows, Map<String, Long> contentIds, String dataVersion) {
        for (Map<String, String> row : rows) {
            jdbc.update("INSERT INTO metric_snapshot (id, public_id, content_id, snapshot_at, like_count, favorite_count, comment_count, repost_count, "
                            + "share_count, view_count, is_simulated, data_version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)",
                    id(row, "snapshot_id"), row.get("snapshot_id"), required(contentIds, row.get("content_id"), "metric content"), timestamp(row, "snapshot_at"),
                    longValue(row, "like_count"), longValue(row, "favorite_count"), longValue(row, "comment_count"),
                    longValue(row, "repost_count"), longValue(row, "share_count"), longValue(row, "view_count"), dataVersion);
        }
    }

    private Map<String, Long> importEvents(List<Map<String, String>> rows, String dataVersion) {
        Map<String, Long> ids = new HashMap<>();
        for (Map<String, String> row : rows) {
            long id = id(row, "event_code");
            jdbc.update("INSERT INTO public_opinion_event (id, event_code, event_title, event_summary, business_topic_code, issue_code, "
                            + "current_risk_level, potential_risk_level, priority_code, status_code, event_start_at, event_end_at, version, is_simulated, data_version) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'P2', 'NEW', ?, ?, 0, 1, ?)",
                    id, row.get("event_code"), row.get("event_title"), nullable(row, "event_summary"), row.get("business_topic_code"),
                    nullable(row, "issue_code"), row.get("current_risk_level"), row.get("potential_risk_level"),
                    timestamp(row, "event_start_at"), timestamp(row, "event_end_at"), dataVersion);
            ids.put(row.get("event_code"), id);
        }
        return ids;
    }

    private void importEventRelations(List<Map<String, String>> rows, Map<String, Long> eventIds, Map<String, Long> contentIds,
                                      String dataVersion) {
        for (Map<String, String> row : rows) {
            jdbc.update("INSERT INTO event_content_relation (id, public_id, event_id, content_id, relation_type_code, is_primary, relation_confidence, related_at, is_simulated, data_version) "
                            + "VALUES (?, ?, ?, ?, ?, ?, 1.0000, ?, 1, ?)",
                    id(row, "relation_id"), row.get("relation_id"), required(eventIds, row.get("event_code"), "event relation event"),
                    required(contentIds, row.get("content_id"), "event relation content"), row.get("relation_type_code"),
                    integer(row, "is_primary"), timestamp(row, "created_at"), dataVersion);
        }
    }

    private void importPropagationRelations(List<Map<String, String>> rows, Map<String, Long> contentIds, String dataVersion) {
        for (Map<String, String> row : rows) {
            jdbc.update("INSERT INTO content_propagation_relation (id, public_id, source_content_id, target_content_id, relation_type_code, related_at, "
                            + "is_simulated, data_version) VALUES (?, ?, ?, ?, ?, ?, 1, ?)",
                    id(row, "relation_id"), row.get("relation_id"), required(contentIds, row.get("source_content_id"), "propagation source"),
                    required(contentIds, row.get("target_content_id"), "propagation target"), row.get("relation_type_code"),
                    timestamp(row, "created_at"), dataVersion);
        }
    }

    private void importGroundTruth(List<Map<String, String>> rows, Map<String, Long> contentIds, Map<String, Long> eventIds,
                                   String dataVersion) {
        for (Map<String, String> row : rows) {
            Long eventId = row.get("ground_truth_event_code").isBlank() ? null
                    : required(eventIds, row.get("ground_truth_event_code"), "Ground Truth event");
            jdbc.update("INSERT INTO mock_ground_truth (id, public_id, label_id, opinion_id, event_id, is_relevant, sentiment_code, stance_code, "
                            + "content_type_code, business_topic_code, issue_code, risk_type_json, core_appeal, need_handling, "
                            + "current_risk_level, potential_risk_level, trend_direction, primary_department, assist_departments, "
                            + "manual_review_required, confidence, label_source_code, is_simulated, data_version) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, JSON_ARRAY(), ?, 1.0000, ?, 1, ?)",
                    id(row, "id"), row.get("id"), row.get("id"), required(contentIds, row.get("content_id"), "Ground Truth content"), eventId,
                    integer(row, "is_relevant"), row.get("sentiment_code"), row.get("stance_code"), row.get("content_type_code"),
                    nullable(row, "primary_business_category_code"), nullable(row, "issue_code"), nullable(row, "risk_type_codes"),
                    nullable(row, "label_reason"),
                    integer(row, "need_handling"), row.get("current_risk_level"), row.get("potential_risk_level"),
                    nullable(row, "propagation_curve_code"), manualReview(row), row.get("label_version"), dataVersion);
        }
    }

    private int manualReview(Map<String, String> row) {
        return ("HIGH".equals(row.get("current_risk_level")) || "CRITICAL".equals(row.get("current_risk_level"))) ? 1 : 0;
    }

    private Map<String, Integer> expectedCounts(ValidatedMockData data) {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("publisher_account", data.rows("source_account.csv").size());
        counts.put("raw_public_opinion", data.rows("raw_public_opinion.csv").size());
        counts.put("public_opinion_comment", data.rows("public_opinion_comment.csv").size());
        counts.put("metric_snapshot", data.rows("metric_snapshot.csv").size());
        counts.put("public_opinion_event", data.rows("public_opinion_event.csv").size());
        counts.put("event_content_relation", data.rows("event_content_relation.csv").size());
        counts.put("content_propagation_relation", data.rows("content_propagation_relation.csv").size());
        counts.put("mock_ground_truth", data.rows("simulation_ground_truth.csv").size());
        return counts;
    }

    private void verifyImportedCounts(String version, Map<String, Integer> expected) {
        verifyCount("publisher_account", "SELECT COUNT(*) FROM publisher_account WHERE is_simulated = 1 AND data_version = ?", expected.get("publisher_account"), version);
        verifyCount("raw_public_opinion", "SELECT COUNT(*) FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ?", expected.get("raw_public_opinion"), version);
        verifyCount("public_opinion_comment", "SELECT COUNT(*) FROM public_opinion_comment WHERE is_simulated = 1 AND data_version = ?", expected.get("public_opinion_comment"), version);
        verifyCount("metric_snapshot", "SELECT COUNT(*) FROM metric_snapshot WHERE is_simulated = 1 AND data_version = ?", expected.get("metric_snapshot"), version);
        verifyCount("public_opinion_event", "SELECT COUNT(*) FROM public_opinion_event WHERE is_simulated = 1 AND data_version = ?", expected.get("public_opinion_event"), version);
        verifyCount("event_content_relation", "SELECT COUNT(*) FROM event_content_relation WHERE is_simulated = 1 AND data_version = ?", expected.get("event_content_relation"), version);
        verifyCount("content_propagation_relation", "SELECT COUNT(*) FROM content_propagation_relation WHERE is_simulated = 1 AND data_version = ?",
                expected.get("content_propagation_relation"), version);
        verifyCount("mock_ground_truth", "SELECT COUNT(*) FROM mock_ground_truth WHERE is_simulated = 1 AND data_version = ?",
                expected.get("mock_ground_truth"), version);
        Integer analysisCount = jdbc.queryForObject("SELECT COUNT(*) FROM content_analysis", Integer.class);
        if (analysisCount == null || analysisCount != 0) throw new IllegalStateException("content_analysis must remain empty");
    }

    private void verifyImportedSemantics(String version) {
        verifyZero("publisher-account business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT platform_id, source_account_id FROM publisher_account WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY platform_id, source_account_id HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("opinion business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT platform_id, source_content_id FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY platform_id, source_content_id HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("comment business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT platform_id, source_comment_id FROM public_opinion_comment WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY platform_id, source_comment_id HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("metric business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT content_id, snapshot_at FROM metric_snapshot WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY content_id, snapshot_at HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("event business uniqueness", "SELECT COUNT(*) FROM (SELECT event_code FROM public_opinion_event "
                + "WHERE is_simulated = 1 AND data_version = ? GROUP BY event_code HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("event relation business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT event_id, content_id, relation_type_code FROM event_content_relation WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY event_id, content_id, relation_type_code HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("propagation relation business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT source_content_id, target_content_id, relation_type_code FROM content_propagation_relation "
                + "WHERE is_simulated = 1 AND data_version = ? GROUP BY source_content_id, target_content_id, relation_type_code "
                + "HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("Ground Truth business uniqueness", "SELECT COUNT(*) FROM ("
                + "SELECT opinion_id FROM mock_ground_truth WHERE is_simulated = 1 AND data_version = ? "
                + "GROUP BY opinion_id HAVING COUNT(*) > 1) duplicate_rows", version);
        verifyZero("comment hierarchy", "SELECT COUNT(*) FROM public_opinion_comment c "
                + "LEFT JOIN public_opinion_comment parent ON parent.id = c.parent_comment_id "
                + "LEFT JOIN public_opinion_comment root ON root.id = c.root_comment_id "
                + "WHERE c.is_simulated = 1 AND c.data_version = ? AND ("
                + "(c.comment_level = 1 AND (c.parent_comment_id IS NOT NULL OR c.root_comment_id IS NOT NULL)) OR "
                + "(c.comment_level = 2 AND (c.parent_comment_id IS NULL OR c.root_comment_id IS NULL "
                + "OR parent.comment_level <> 1 OR root.comment_level <> 1 OR c.parent_comment_id <> c.root_comment_id "
                + "OR parent.content_id <> c.content_id OR root.content_id <> c.content_id)))", version);
        verifyZero("metric ordering", "SELECT COUNT(*) FROM (SELECT like_count, favorite_count, comment_count, repost_count, share_count, "
                + "view_count, LAG(like_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_like, "
                + "LAG(favorite_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_favorite, "
                + "LAG(comment_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_comment, "
                + "LAG(repost_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_repost, "
                + "LAG(share_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_share, "
                + "LAG(view_count) OVER (PARTITION BY content_id ORDER BY snapshot_at) previous_view "
                + "FROM metric_snapshot WHERE is_simulated = 1 AND data_version = ?) snapshots WHERE previous_like IS NOT NULL "
                + "AND (like_count < previous_like OR favorite_count < previous_favorite OR comment_count < previous_comment "
                + "OR repost_count < previous_repost OR share_count < previous_share OR view_count < previous_view)", version);
        verifyZero("event relation version consistency", "SELECT COUNT(*) FROM event_content_relation relation "
                + "JOIN public_opinion_event event ON event.id = relation.event_id "
                + "JOIN raw_public_opinion opinion ON opinion.id = relation.content_id "
                + "WHERE relation.is_simulated = 1 AND relation.data_version = ? AND (event.is_simulated <> 1 "
                + "OR opinion.is_simulated <> 1 OR event.data_version <> ? OR opinion.data_version <> ?)", version, version, version);
        verifyZero("event minimum content count", "SELECT COUNT(*) FROM (SELECT event.id FROM public_opinion_event event "
                + "LEFT JOIN event_content_relation relation ON relation.event_id = event.id AND relation.is_simulated = 1 "
                + "AND relation.data_version = ? WHERE event.is_simulated = 1 AND event.data_version = ? GROUP BY event.id "
                + "HAVING COUNT(relation.id) < 2) incomplete_events", version, version);
    }

    private void seedHighValueEventChains(String version) {
        if (HIGH_VALUE_EVENTS.size() < 10 || HIGH_VALUE_EVENTS.size() > 20) {
            throw new IllegalStateException("High-value demo event count must be 10 to 20");
        }
        for (int index = 0; index < HIGH_VALUE_EVENTS.size(); index++) {
            HighValueEvent pinned = HIGH_VALUE_EVENTS.get(index);
            Map<String, Object> event = one("SELECT id,event_code,event_title,event_summary,business_topic_code,current_risk_level,potential_risk_level FROM public_opinion_event WHERE event_code=? AND data_version=?", pinned.eventCode(), version);
            if (event == null) throw new IllegalStateException("Pinned high-value event is missing: " + pinned.eventCode());
            long eventId = number(event, "id");
            LocalDateTime time = DEMO_CHAIN_TIME.plusMinutes(index * 5L);
            upsertDemoDefault(pinned, event, index);
            String riskId = seedRiskAssessment(event, eventId, time);
            String reviewId = seedManualReview(event, eventId, pinned, time.plusMinutes(1));
            String routeId = seedRouting(eventId, pinned, time.plusMinutes(2));
            String workId = seedWorkOrder(event, eventId, pinned, routeId, time.plusMinutes(3));
            if ("COMPLETED".equals(pinned.workOrderStatus())) seedFeedback(eventId, workId, time.plusMinutes(4));
            seedKnowledgeCandidate(event, eventId, pinned, workId, riskId, routeId, reviewId, time.plusMinutes(5));
            seedStateAndLog(eventId, pinned, workId, time.plusMinutes(6));
        }
    }

    private void upsertDemoDefault(HighValueEvent pinned, Map<String, Object> event, int index) {
        long id = idGenerator.nextId();
        jdbc.update("INSERT INTO demo_event_workflow_default (id,event_code,issue_code,default_work_order_title,default_handling_requirement,source) "
                        + "VALUES (?,?,?,?,?,'DEMO_BASELINE') ON DUPLICATE KEY UPDATE issue_code=VALUES(issue_code), "
                        + "default_work_order_title=VALUES(default_work_order_title), default_handling_requirement=VALUES(default_handling_requirement)",
                id, pinned.eventCode(), pinned.demoIssueCode(), "【高价值事件】" + text(event, "event_title"),
                "固定高价值事件链路第 " + (index + 1) + " 条：核查事实、确认责任部门、输出处置反馈并沉淀知识候选。");
    }

    private String seedRiskAssessment(Map<String, Object> event, long eventId, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("RAS", null, id);
        String current = text(event, "current_risk_level"), potential = text(event, "potential_risk_level");
        jdbc.update("INSERT INTO event_risk_assessment (id,public_id,event_id,assessment_key,assessment_version,rule_version,assessment_time,input_fingerprint,assessment_status,current_risk_score,current_risk_level,potential_risk_score,potential_risk_level,trend_direction,escalation_probability,confidence,data_completeness,analysis_source_code,feature_snapshot,factor_contributions,evidence) "
                        + "VALUES (?,?,?,?,1,'event-risk-rule-v1',?,?, 'SUCCESS',?,?,?,?, 'PINNED_DEMO_CHAIN',0.2000,0.9000,1.0000,'MOCK_HIGH_VALUE_CHAIN',CAST(? AS JSON),CAST(? AS JSON),CAST(? AS JSON))",
                id, publicId, eventId, "event-risk-baseline-v1", Timestamp.valueOf(time), sha256("risk:" + text(event, "event_code")),
                score(current), current, score(potential), potential,
                json(Map.of("eventCode", text(event, "event_code"), "source", "HIGH_VALUE_DEMO_CHAIN")),
                json(List.of(Map.of("factorCode", "PINNED_EVENT", "factorName", "固定高价值事件", "contribution", 1))),
                json(List.of(Map.of("evidenceType", "EVENT", "summary", text(event, "event_title")))));
        return publicId;
    }

    private String seedManualReview(Map<String, Object> event, long eventId, HighValueEvent pinned, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("REV", null, id);
        jdbc.update("INSERT INTO event_manual_review (id,public_id,event_id,model_current_risk_level,model_potential_risk_level,manual_current_risk_level,manual_potential_risk_level,review_decision,review_comment,reviewer,reviewed_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id, publicId, eventId, text(event, "current_risk_level"), text(event, "potential_risk_level"),
                text(event, "current_risk_level"), text(event, "potential_risk_level"), "CONFIRMED",
                "固定高价值事件已完成风险复核。", "SYSTEM_DEMO", Timestamp.valueOf(time));
        return publicId;
    }

    private String seedRouting(long eventId, HighValueEvent pinned, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("ROU", null, id);
        List<String> assists = new ArrayList<>(strings(value("SELECT assist_departments_json FROM demo_issue_route_mapping WHERE issue_code=?", pinned.demoIssueCode())));
        if (!assists.contains("OPINION_PR")) assists.add("OPINION_PR");
        assists = assists.stream().filter(code -> !code.equals(pinned.primaryDepartment())).distinct().toList();
        jdbc.update("INSERT INTO routing_record (id,public_id,event_id,issue_code,recommended_primary_department,recommended_assist_departments_json,final_primary_department,final_assist_departments_json,route_reasons_json,manual_confirmed,operator,created_at) "
                        + "VALUES (?,?,?,?,?,CAST(? AS JSON),?,CAST(? AS JSON),CAST(? AS JSON),1,'SYSTEM_DEMO',?)",
                id, publicId, eventId, pinned.demoIssueCode(), pinned.primaryDepartment(), json(assists), pinned.primaryDepartment(), json(assists),
                json(List.of(Map.of("code", "HIGH_VALUE_PINNED", "detail", "固定高价值事件默认路由"), Map.of("code", "DEMO_ISSUE_MAPPING", "detail", pinned.demoIssueCode()))),
                Timestamp.valueOf(time));
        return publicId;
    }

    private String seedWorkOrder(Map<String, Object> event, long eventId, HighValueEvent pinned, String routeId, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("WO", null, id);
        Long routePk = jdbc.queryForObject("SELECT id FROM routing_record WHERE public_id=?", Long.class, routeId);
        Timestamp acceptedAt = List.of("ACCEPTED", "IN_PROGRESS", "COMPLETED").contains(pinned.workOrderStatus()) ? Timestamp.valueOf(time.plusMinutes(1)) : null;
        Timestamp completedAt = "COMPLETED".equals(pinned.workOrderStatus()) ? Timestamp.valueOf(time.plusMinutes(2)) : null;
        jdbc.update("INSERT INTO work_order (id,public_id,event_id,routing_record_id,title,primary_department,status,priority,assignee,handling_requirement,created_at,accepted_at,completed_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                id, publicId, eventId, routePk, "【高价值事件】" + text(event, "event_title"), pinned.primaryDepartment(),
                WorkOrderStatusAdapter.toPersistedStatus(pinned.workOrderStatus()), text(event, "potential_risk_level"), acceptedAt == null ? null : "SYSTEM_HANDLER",
                "固定链路工单：完成事实核验、口径确认、用户沟通和处置结果沉淀。", Timestamp.valueOf(time), acceptedAt, completedAt);
        return publicId;
    }

    private void seedFeedback(long eventId, String workId, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("FDB", null, id);
        Long workPk = jdbc.queryForObject("SELECT id FROM work_order WHERE public_id=?", Long.class, workId);
        jdbc.update("INSERT INTO handling_feedback (id,public_id,work_order_id,handling_result,action_taken,customer_contact_result,public_response_status,feedback_operator,created_at) VALUES (?,?,?,?,?,?,?,?,?)",
                id, publicId, workPk, "已完成固定高价值事件处置反馈。", "完成核查并沉淀处置经验。", "已完成客户沟通", "不需要公开回应", "SYSTEM_HANDLER", Timestamp.valueOf(time));
        insertOperationLog(eventId, "WORK_ORDER_FEEDBACK", "固定链路工单已提交反馈", publicId, time);
    }

    private void seedKnowledgeCandidate(Map<String, Object> event, long eventId, HighValueEvent pinned, String workId, String riskId, String routeId, String reviewId, LocalDateTime time) {
        long id = idGenerator.nextId();
        String publicId = PublicIdCodec.encode("KC", null, id);
        Long workPk = jdbc.queryForObject("SELECT id FROM work_order WHERE public_id=?", Long.class, workId);
        Map<String, Object> content = Map.of("generationMode", "FALLBACK_TEMPLATE", "eventBackground", text(event, "event_summary"),
                "coreIssue", pinned.demoIssueCode(), "handlingActions", List.of("事实核查", "部门协同", "客户沟通", "经验沉淀"),
                "finalResult", "固定高价值事件链路完整，可用于端到端演示。", "effectiveExperience", "保留事件、风险、路由、工单与知识候选之间的同源绑定。");
        Map<String, Object> source = Map.of("event", Map.of("eventId", text(event, "event_code"), "title", text(event, "event_title")),
                "riskAssessmentId", riskId, "manualReviewId", reviewId, "routingId", routeId, "workOrderId", workId,
                "primaryContentCount", count("SELECT COUNT(*) FROM event_content_relation WHERE event_id=? AND relation_type_code='PRIMARY_CONTENT'", eventId));
        jdbc.update("INSERT INTO knowledge_candidate (id,public_id,event_id,work_order_id,candidate_type,title,business_category_code,issue_code,current_risk_level,potential_risk_level,primary_department_code,assist_departments_json,candidate_content_json,source_summary_json,knowledge_value_score,knowledge_value_reasons_json,status,created_by,created_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,CAST(? AS JSON),CAST(? AS JSON),CAST(? AS JSON),?,CAST(? AS JSON),?,?,?)",
                id, publicId, eventId, workPk, "CASE_AND_SOP", "【高价值事件知识候选】" + text(event, "event_title"), text(event, "business_topic_code"),
                pinned.demoIssueCode(), text(event, "current_risk_level"), text(event, "potential_risk_level"), pinned.primaryDepartment(), json(List.of("OPINION_PR")),
                json(content), json(source), new BigDecimal("88.00"), json(List.of("高价值事件", "链路完整", "可复用处置经验")), pinned.knowledgeStatus(), "SYSTEM_DEMO", Timestamp.valueOf(time));
    }

    private void seedStateAndLog(long eventId, HighValueEvent pinned, String workId, LocalDateTime time) {
        long id = idGenerator.nextId();
        jdbc.update("INSERT INTO event_demo_state (id,public_id,event_id,workflow_status,updated_at) VALUES (?,?,?,?,?) ON DUPLICATE KEY UPDATE workflow_status=VALUES(workflow_status), updated_at=VALUES(updated_at)",
                id, PublicIdCodec.encode("EWS", null, id), eventId, pinned.workflowStatus(), Timestamp.valueOf(time));
        insertOperationLog(eventId, "EVENT_" + pinned.workflowStatus(), "固定高价值事件链路已补齐", workId, time.plusMinutes(1));
    }

    private void insertOperationLog(long eventId, String type, String summary, String related, LocalDateTime time) {
        long id = idGenerator.nextId();
        jdbc.update("INSERT INTO event_operation_log (id,public_id,event_id,operation_type,operation_summary,operator,related_public_id,created_at) VALUES (?,?,?,?,?,?,?,?)",
                id, PublicIdCodec.encode("OPL", null, id), eventId, type, summary, "SYSTEM_DEMO", related, Timestamp.valueOf(time));
    }

    private void verifyHighValueEventChains(String version) {
        for (HighValueEvent pinned : HIGH_VALUE_EVENTS) {
            Map<String, Object> event = one("SELECT id FROM public_opinion_event WHERE event_code=? AND is_simulated=1 AND data_version=?", pinned.eventCode(), version);
            if (event == null) throw new IllegalStateException("Missing pinned event: " + pinned.eventCode());
            long eventId = number(event, "id");
            if (eventId != PublicIdCodec.decode(pinned.eventCode())) throw new IllegalStateException("Unstable event_id for " + pinned.eventCode());
            requireAtLeast("event_content_relation", pinned.eventCode(), 2, "SELECT COUNT(*) FROM event_content_relation relation JOIN raw_public_opinion opinion ON opinion.id=relation.content_id WHERE relation.event_id=? AND relation.relation_type_code='PRIMARY_CONTENT' AND relation.is_simulated=1 AND opinion.is_simulated=1 AND relation.data_version=? AND opinion.data_version=?", eventId, version, version);
            requireAtLeast("risk assessment", pinned.eventCode(), 1, "SELECT COUNT(*) FROM event_risk_assessment WHERE event_id=? AND assessment_key='event-risk-baseline-v1' AND assessment_status IN ('SUCCESS','PARTIAL')", eventId);
            requireAtLeast("routing", pinned.eventCode(), 1, "SELECT COUNT(*) FROM routing_record WHERE event_id=? AND manual_confirmed=1", eventId);
            requireAtLeast("work_order", pinned.eventCode(), 1, "SELECT COUNT(*) FROM work_order work JOIN routing_record route ON route.id=work.routing_record_id WHERE work.event_id=? AND route.event_id=work.event_id", eventId);
            requireAtLeast("knowledge_candidate", pinned.eventCode(), 1, "SELECT COUNT(*) FROM knowledge_candidate candidate JOIN work_order work ON work.id=candidate.work_order_id WHERE candidate.event_id=? AND work.event_id=candidate.event_id", eventId);
        }
    }

    private void clearDemoWorkflowForVersion(String version) {
        clearDemoWorkflow("event.is_simulated = 1 AND event.data_version = ?", version);
    }

    private void clearDemoWorkflowForSimulatedEvents() {
        clearDemoWorkflow("event.is_simulated = 1");
    }

    private void clearDemoWorkflow(String eventPredicate, Object... args) {
        jdbc.update("DELETE cancel FROM work_order_cancellation_request cancel JOIN work_order work ON work.id=cancel.work_order_id JOIN public_opinion_event event ON event.id=work.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE cancel FROM work_order_cancellation_request cancel JOIN public_opinion_event event ON event.id=cancel.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE draft FROM handling_plan_draft draft JOIN public_opinion_event event ON event.id=draft.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE adoption FROM handling_recommendation_adoption_record adoption JOIN event_handling_recommendation recommendation ON recommendation.id=adoption.recommendation_id JOIN public_opinion_event event ON event.id=recommendation.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE recommendation FROM event_handling_recommendation recommendation JOIN public_opinion_event event ON event.id=recommendation.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE assessment FROM event_multi_agent_assessment assessment JOIN public_opinion_event event ON event.id=assessment.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE run FROM event_agent_run run JOIN public_opinion_event event ON event.id=run.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE defaults FROM demo_event_workflow_default defaults JOIN public_opinion_event event ON event.event_code=defaults.event_code WHERE " + eventPredicate, args);
        // Published case records and their review history can legitimately be
        // generated from a simulated candidate. Delete their dependants before
        // the candidate itself; otherwise the local-only reset violates the
        // restrictive knowledge-governance foreign keys.
        jdbc.update("DELETE review FROM knowledge_review_record review JOIN knowledge_candidate candidate ON candidate.id=review.candidate_id JOIN public_opinion_event event ON event.id=candidate.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE version FROM case_version version JOIN case_record case_row ON case_row.id=version.case_id JOIN knowledge_candidate candidate ON candidate.id=case_row.source_candidate_id JOIN public_opinion_event event ON event.id=candidate.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE case_row FROM case_record case_row JOIN knowledge_candidate candidate ON candidate.id=case_row.source_candidate_id JOIN public_opinion_event event ON event.id=candidate.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE relation FROM knowledge_source_relation relation JOIN knowledge_candidate candidate ON candidate.public_id=relation.knowledge_public_id JOIN public_opinion_event event ON event.id=candidate.event_id WHERE relation.knowledge_type='CANDIDATE' AND " + eventPredicate, args);
        jdbc.update("DELETE candidate FROM knowledge_candidate candidate JOIN public_opinion_event event ON event.id=candidate.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE feedback FROM handling_feedback feedback JOIN work_order work ON work.id=feedback.work_order_id JOIN public_opinion_event event ON event.id=work.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE work FROM work_order work JOIN public_opinion_event event ON event.id=work.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE route FROM routing_record route JOIN public_opinion_event event ON event.id=route.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE review FROM event_manual_review review JOIN public_opinion_event event ON event.id=review.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE observation FROM observation_record observation JOIN public_opinion_event event ON event.id=observation.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE log FROM event_operation_log log JOIN public_opinion_event event ON event.id=log.event_id WHERE " + eventPredicate, args);
        jdbc.update("DELETE state FROM event_demo_state state JOIN public_opinion_event event ON event.id=state.event_id WHERE " + eventPredicate, args);
    }

    private void verifyNoBusinessTextMarkers(String version) {
        String marker = "模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+";
        verifyZero("publisher text markers", "SELECT COUNT(*) FROM publisher_account WHERE is_simulated = 1 AND data_version = ? "
                + "AND CONCAT_WS(' ', display_name, profile_url) REGEXP ?", version, marker);
        verifyZero("opinion text markers", "SELECT COUNT(*) FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ? "
                + "AND CONCAT_WS(' ', title, content_text, cleaned_text, source_url, raw_payload) REGEXP ?", version, marker);
        verifyZero("comment text markers", "SELECT COUNT(*) FROM public_opinion_comment WHERE is_simulated = 1 AND data_version = ? "
                + "AND comment_text REGEXP ?", version, marker);
        verifyZero("event text markers", "SELECT COUNT(*) FROM public_opinion_event WHERE is_simulated = 1 AND data_version = ? "
                + "AND CONCAT_WS(' ', event_title, event_summary) REGEXP ?", version, marker);
        verifyZero("Ground Truth text markers", "SELECT COUNT(*) FROM mock_ground_truth WHERE is_simulated = 1 AND data_version = ? "
                + "AND CONCAT_WS(' ', core_appeal, label_source_code) REGEXP ?", version, marker);
    }

    private void verifyCount(String name, String sql, int expected, Object parameter) {
        Integer count = jdbc.queryForObject(sql, Integer.class, parameter);
        if (count == null || count != expected) {
            throw new IllegalStateException("Unexpected " + name + " count: expected " + expected + ", got " + count);
        }
    }

    private void verifyZero(String name, String sql, Object... parameters) {
        Integer count = jdbc.queryForObject(sql, Integer.class, parameters);
        if (count == null || count != 0) {
            throw new IllegalStateException("Invalid " + name + ": " + count + " violating rows");
        }
    }

    private void requireAtLeast(String name, String eventCode, int minimum, String sql, Object... parameters) {
        long value = count(sql, parameters);
        if (value < minimum) {
            throw new IllegalStateException("Pinned " + name + " missing for " + eventCode + ": " + value);
        }
    }

    private long count(String sql, Object... parameters) {
        Long value = jdbc.queryForObject(sql, Long.class, parameters);
        return value == null ? 0 : value;
    }

    private Object value(String sql, Object... parameters) {
        List<Object> values = jdbc.query(sql, (rs, row) -> rs.getObject(1), parameters);
        return values.isEmpty() ? null : values.getFirst();
    }

    private Map<String, Object> one(String sql, Object... parameters) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql, parameters);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private long number(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).longValue();
    }

    private String text(Map<String, Object> row, String column) {
        Object value = row.get(column);
        return value == null ? null : String.valueOf(value);
    }

    private BigDecimal score(String riskLevel) {
        return switch (riskLevel) {
            case "CRITICAL" -> new BigDecimal("95.00");
            case "HIGH" -> new BigDecimal("82.00");
            case "MEDIUM" -> new BigDecimal("55.00");
            default -> new BigDecimal("25.00");
        };
    }

    private List<String> strings(Object raw) {
        if (raw == null) return List.of();
        if (raw instanceof List<?> values) return values.stream().map(String::valueOf).toList();
        try {
            return JSON.readValue(String.valueOf(raw), JSON.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String json(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("JSON serialization failed", exception);
        }
    }

    private String sha256(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private long id(Map<String, String> row, String column) {
        try {
            return PublicIdCodec.decode(row.get(column));
        } catch (IllegalArgumentException exception) {
            throw new MockDataValidationException("Invalid public identifier in " + column + ": " + row.get(column), exception);
        }
    }

    private Long required(Map<String, Long> values, String key, String label) {
        Long value = values.get(key);
        if (value == null) throw new IllegalStateException("Missing " + label + " mapping for " + key);
        return value;
    }

    private String key(String first, String second) {
        return first + '\u001f' + second;
    }

    private Integer integer(Map<String, String> row, String column) {
        return Integer.valueOf(row.get(column));
    }

    private Long longValue(Map<String, String> row, String column) {
        return Long.valueOf(row.get(column));
    }

    private String nullable(Map<String, String> row, String column) {
        String value = row.get(column);
        return value == null || value.isBlank() ? null : value;
    }

    private Timestamp timestamp(Map<String, String> row, String column) {
        String value = nullable(row, column);
        return value == null ? null : Timestamp.valueOf(LocalDateTime.parse(value, TIMESTAMP));
    }

    private record HighValueEvent(String eventCode, String demoIssueCode, String primaryDepartment,
                                  String knowledgeStatus, String workflowStatus, String workOrderStatus) {}
}
