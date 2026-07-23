package com.sunflower.reputationrisk.mock.importer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates the immutable SUNFLOWER_MOCK_DATA_V3 manifest and cross-file business keys. */
public final class MockManifestValidator {
    public static final String DATA_VERSION = "SUNFLOWER_MOCK_DATA_V3";
    public static final List<String> REQUIRED_FILES = List.of(
            "source_platform.csv", "source_account.csv", "raw_public_opinion.csv",
            "public_opinion_comment.csv", "metric_snapshot.csv", "public_opinion_event.csv",
            "event_content_relation.csv", "content_propagation_relation.csv", "simulation_ground_truth.csv");
    private static final Set<String> RISK_LEVEL_CODES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> EVENT_STATUS_CODES = Set.of(
            "NEW", "ANALYZED", "REVIEW", "ROUTED", "PROCESSING", "OBSERVING", "CLOSED", "REOPENED");
    private static final Pattern PUBLIC_ID = Pattern.compile("^(?:PUB-[A-Z0-9_]+|OPN-[A-Z0-9_]+|CMT-[A-Z0-9_]+|MET-[A-Z0-9_]+|EVT|ECR|CPR|GTL)-[0-9A-HJKMNP-TV-Z]{13}$");
    private static final List<String> BUSINESS_TEXT_MARKERS = List.of("模拟", "样本", "合成", "测试", "虚构", "评测", "不对应任何真实", "不对应真实");
    private static final List<Pattern> BUSINESS_TEXT_META_PATTERNS = List.of(
            Pattern.compile("(?:记录|评论|受理)(?:编号)?[ ：:：-]*[A-Za-z]*-?\\d{2,}"),
            Pattern.compile("\\b(?:CASE|COMMENT)-\\d+\\b", Pattern.CASE_INSENSITIVE));

    private final MockCsvReader csvReader;

    public MockManifestValidator() {
        this(new MockCsvReader());
    }

    MockManifestValidator(MockCsvReader csvReader) {
        this.csvReader = csvReader;
    }

    public ValidatedMockData validate(Path directory) {
        Path manifestPath = directory.resolve("manifest.properties");
        if (!Files.isRegularFile(manifestPath)) {
            throw new MockDataValidationException("Missing manifest.properties in " + directory);
        }
        Properties manifest = load(manifestPath);
        String batchCode = required(manifest, "data_version");
        if (!DATA_VERSION.equals(batchCode) || !batchCode.equals(required(manifest, "batch_id"))) {
            throw new MockDataValidationException("Only " + DATA_VERSION + " may be imported");
        }

        Map<String, List<Map<String, String>>> rowsByFile = new LinkedHashMap<>();
        for (String fileName : REQUIRED_FILES) {
            Path csvPath = directory.resolve(fileName);
            if (!Files.isRegularFile(csvPath)) {
                throw new MockDataValidationException("Missing required CSV: " + fileName);
            }
            String expectedSha = required(manifest, fileName + ".sha256");
            String actualSha = sha256(csvPath);
            if (!expectedSha.equals(actualSha)) {
                throw new MockDataValidationException("SHA-256 mismatch for " + fileName);
            }
            List<Map<String, String>> rows = csvReader.read(csvPath);
            int expectedCount = Integer.parseInt(required(manifest, fileName + ".record_count"));
            if (rows.size() != expectedCount) {
                throw new MockDataValidationException("Record count mismatch for " + fileName + ": expected "
                        + expectedCount + ", got " + rows.size());
            }
            rowsByFile.put(fileName, rows);
        }
        validateBusinessKeys(rowsByFile, batchCode);
        return new ValidatedMockData(directory, batchCode, sha256(manifestPath), Map.copyOf(rowsByFile));
    }

    private void validateBusinessKeys(Map<String, List<Map<String, String>>> data, String dataVersion) {
        List<Map<String, String>> platforms = data.get("source_platform.csv");
        List<Map<String, String>> accounts = data.get("source_account.csv");
        List<Map<String, String>> opinions = data.get("raw_public_opinion.csv");
        List<Map<String, String>> comments = data.get("public_opinion_comment.csv");
        List<Map<String, String>> metrics = data.get("metric_snapshot.csv");
        List<Map<String, String>> events = data.get("public_opinion_event.csv");
        List<Map<String, String>> eventRelations = data.get("event_content_relation.csv");
        List<Map<String, String>> propagationRelations = data.get("content_propagation_relation.csv");
        List<Map<String, String>> groundTruth = data.get("simulation_ground_truth.csv");

        unique(platforms, "source_platform.csv", "platform_code");
        unique(accounts, "source_account.csv", "publisher_id");
        unique(accounts, "source_account.csv", "platform_code", "source_account_id");
        unique(opinions, "raw_public_opinion.csv", "content_id");
        unique(opinions, "raw_public_opinion.csv", "platform_code", "source_content_id");
        unique(comments, "public_opinion_comment.csv", "comment_id");
        unique(comments, "public_opinion_comment.csv", "platform_code", "source_comment_id");
        unique(metrics, "metric_snapshot.csv", "content_id", "snapshot_at");
        unique(events, "public_opinion_event.csv", "event_code");
        unique(eventRelations, "event_content_relation.csv", "relation_id");
        unique(propagationRelations, "content_propagation_relation.csv", "relation_id");
        unique(propagationRelations, "content_propagation_relation.csv", "source_content_id", "target_content_id", "relation_type_code");
        unique(groundTruth, "simulation_ground_truth.csv", "id");
        unique(groundTruth, "simulation_ground_truth.csv", "content_id");

        validateVersion(data, dataVersion);
        validatePublicIdentifiers(accounts, opinions, comments, metrics, events, eventRelations, propagationRelations, groundTruth);
        validateBusinessText(data);
        Set<String> platformCodes = values(platforms, "platform_code");
        Set<String> accountKeys = compositeValues(accounts, "platform_code", "publisher_id");
        Set<String> contentIds = values(opinions, "content_id");
        Set<String> eventCodes = values(events, "event_code");
        Map<String, Map<String, String>> commentsById = index(comments, "comment_id");

        for (Map<String, String> row : accounts) {
            requireReference(platformCodes, row.get("platform_code"), "source_account platform");
        }
        for (Map<String, String> row : opinions) {
            requireReference(platformCodes, row.get("platform_code"), "opinion platform");
            requireReference(accountKeys, key(row, "platform_code", "publisher_id"), "opinion account");
        }
        for (Map<String, String> row : comments) {
            requireReference(platformCodes, row.get("platform_code"), "comment platform");
            requireReference(contentIds, row.get("content_id"), "comment content");
            requireReference(accountKeys, key(row, "platform_code", "publisher_id"), "comment account");
            String parent = row.get("parent_comment_id");
            String root = row.get("root_comment_id");
            if (parent.isBlank() != root.isBlank()) {
                throw new MockDataValidationException("Comment parent/root must both be present or absent: " + row.get("comment_id"));
            }
            if (!parent.isBlank()) {
                Map<String, String> parentRow = commentsById.get(parent);
                Map<String, String> rootRow = commentsById.get(root);
                if (parentRow == null || rootRow == null || !row.get("content_id").equals(parentRow.get("content_id"))
                        || !row.get("content_id").equals(rootRow.get("content_id"))
                        || !parentRow.get("parent_comment_id").isBlank() || !rootRow.get("parent_comment_id").isBlank()
                        || !parent.equals(root)) {
                    throw new MockDataValidationException("Comment hierarchy reference is invalid: " + row.get("comment_id"));
                }
            }
        }
        for (Map<String, String> row : metrics) {
            requireReference(contentIds, row.get("content_id"), "metric content");
        }
        for (Map<String, String> row : eventRelations) {
            requireReference(eventCodes, row.get("event_code"), "event relation event");
            requireReference(contentIds, row.get("content_id"), "event relation content");
        }
        for (Map<String, String> row : propagationRelations) {
            requireReference(eventCodes, row.get("event_code"), "propagation relation event");
            requireReference(contentIds, row.get("source_content_id"), "propagation relation source content");
            requireReference(contentIds, row.get("target_content_id"), "propagation relation target content");
            if (row.get("source_content_id").equals(row.get("target_content_id"))) {
                throw new MockDataValidationException("Propagation relation cannot reference itself: " + row.get("relation_id"));
            }
        }
        if (groundTruth.size() != opinions.size()) {
            throw new MockDataValidationException("Every opinion must have exactly one Ground Truth row");
        }
        for (Map<String, String> row : groundTruth) {
            requireReference(contentIds, row.get("content_id"), "Ground Truth content");
            requireEnum(RISK_LEVEL_CODES, row.get("current_risk_level"), "Ground Truth current risk");
            requireEnum(RISK_LEVEL_CODES, row.get("potential_risk_level"), "Ground Truth potential risk");
            if ("1".equals(row.get("should_cluster"))) {
                requireReference(eventCodes, row.get("ground_truth_event_code"), "Ground Truth event");
            } else if (!row.get("ground_truth_event_code").isBlank()) {
                throw new MockDataValidationException("Unclustered Ground Truth must not reference an event: " + row.get("id"));
            }
        }
        for (Map<String, String> row : events) {
            requireEnum(RISK_LEVEL_CODES, row.get("current_risk_level"), "event current risk");
            requireEnum(RISK_LEVEL_CODES, row.get("potential_risk_level"), "event potential risk");
        }
        if (!EVENT_STATUS_CODES.contains("NEW")) {
            throw new MockDataValidationException("Importer event status NEW is not part of the frozen API vocabulary");
        }
    }

    private void validateVersion(Map<String, List<Map<String, String>>> data, String expectedVersion) {
        for (Map.Entry<String, List<Map<String, String>>> entry : data.entrySet()) {
            boolean dynamicFile = !"source_platform.csv".equals(entry.getKey());
            for (Map<String, String> row : entry.getValue()) {
                if (dynamicFile && (!row.containsKey("data_version") || !expectedVersion.equals(row.get("data_version")))) {
                    throw new MockDataValidationException("Unexpected data_version in " + entry.getKey());
                }
                if (dynamicFile && (!row.containsKey("is_simulated") || !"1".equals(row.get("is_simulated")))) {
                    throw new MockDataValidationException("Unexpected is_simulated value in " + entry.getKey());
                }
            }
        }
    }

    private void validatePublicIdentifiers(List<Map<String, String>> accounts, List<Map<String, String>> opinions,
                                           List<Map<String, String>> comments, List<Map<String, String>> metrics,
                                           List<Map<String, String>> events, List<Map<String, String>> eventRelations,
                                           List<Map<String, String>> propagationRelations, List<Map<String, String>> groundTruth) {
        Set<String> identifiers = new HashSet<>();
        addPublicIdentifiers(identifiers, accounts, "publisher_id");
        addPublicIdentifiers(identifiers, opinions, "content_id");
        addPublicIdentifiers(identifiers, comments, "comment_id");
        addPublicIdentifiers(identifiers, metrics, "snapshot_id");
        addPublicIdentifiers(identifiers, events, "event_code");
        addPublicIdentifiers(identifiers, eventRelations, "relation_id");
        addPublicIdentifiers(identifiers, propagationRelations, "relation_id");
        addPublicIdentifiers(identifiers, groundTruth, "id");
    }

    private void addPublicIdentifiers(Set<String> identifiers, List<Map<String, String>> rows, String column) {
        for (Map<String, String> row : rows) {
            String value = row.get(column);
            if (value == null || !PUBLIC_ID.matcher(value).matches() || !identifiers.add(value)) {
                throw new MockDataValidationException("Invalid or duplicate public identifier: " + value);
            }
        }
    }

    private void validateBusinessText(Map<String, List<Map<String, String>>> data) {
        Map<String, List<String>> fields = Map.of(
                "source_account.csv", List.of("display_name", "profile_url", "profile_description"),
                "raw_public_opinion.csv", List.of("title", "content_text", "source_url", "raw_payload"),
                "public_opinion_comment.csv", List.of("comment_text"),
                "public_opinion_event.csv", List.of("event_title", "event_summary"),
                "simulation_ground_truth.csv", List.of("label_reason"));
        for (Map.Entry<String, List<String>> entry : fields.entrySet()) {
            for (Map<String, String> row : data.get(entry.getKey())) {
                for (String field : entry.getValue()) {
                    String value = row.getOrDefault(field, "");
                    if (BUSINESS_TEXT_MARKERS.stream().anyMatch(value::contains)
                            || BUSINESS_TEXT_META_PATTERNS.stream().anyMatch(pattern -> pattern.matcher(value).find())) {
                        throw new MockDataValidationException("Business-visible marker in " + entry.getKey() + "." + field);
                    }
                }
            }
        }
    }

    private Properties load(Path manifestPath) {
        Properties properties = new Properties();
        try (InputStream stream = Files.newInputStream(manifestPath)) {
            properties.load(stream);
            return properties;
        } catch (IOException exception) {
            throw new MockDataValidationException("Cannot read manifest: " + manifestPath, exception);
        }
    }

    private String required(Properties properties, String name) {
        String value = properties.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new MockDataValidationException("Manifest is missing " + name);
        }
        return value;
    }

    private String sha256(Path path) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte value : digest) result.append(String.format("%02x", value));
            return result.toString();
        } catch (NoSuchAlgorithmException | IOException exception) {
            throw new MockDataValidationException("Cannot calculate SHA-256 for " + path, exception);
        }
    }

    private void unique(List<Map<String, String>> rows, String fileName, String... columns) {
        Set<String> values = new HashSet<>();
        for (Map<String, String> row : rows) {
            String value = key(row, columns);
            if (value.contains("\u0000") || !values.add(value)) {
                throw new MockDataValidationException("Duplicate or blank business key in " + fileName);
            }
        }
    }

    private Set<String> values(List<Map<String, String>> rows, String column) {
        Set<String> values = new HashSet<>();
        for (Map<String, String> row : rows) values.add(row.get(column));
        return values;
    }

    private Set<String> compositeValues(List<Map<String, String>> rows, String... columns) {
        Set<String> values = new HashSet<>();
        for (Map<String, String> row : rows) values.add(key(row, columns));
        return values;
    }

    private Map<String, Map<String, String>> index(List<Map<String, String>> rows, String column) {
        Map<String, Map<String, String>> result = new HashMap<>();
        for (Map<String, String> row : rows) result.put(row.get(column), row);
        return result;
    }

    private void requireReference(Set<String> candidates, String reference, String label) {
        if (reference == null || reference.isBlank() || !candidates.contains(reference)) {
            throw new MockDataValidationException("Missing " + label + " reference: " + reference);
        }
    }

    private void requireEnum(Set<String> candidates, String value, String label) {
        if (value == null || !candidates.contains(value)) {
            throw new MockDataValidationException("Invalid " + label + " code: " + value);
        }
    }

    private String key(Map<String, String> row, String... columns) {
        StringBuilder key = new StringBuilder();
        for (String column : columns) {
            String value = row.get(column);
            if (value == null || value.isBlank()) return "\u0000";
            if (!key.isEmpty()) key.append('\u001f');
            key.append(value);
        }
        return key.toString();
    }
}
