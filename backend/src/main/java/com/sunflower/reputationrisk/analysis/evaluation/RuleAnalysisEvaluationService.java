package com.sunflower.reputationrisk.analysis.evaluation;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Offline-only Rule baseline evaluation. Ground Truth is read here, never by the analysis path. */
@Service
@Profile("mock-local")
public class RuleAnalysisEvaluationService {
    private static final String RULE_ANALYSIS_KEY = "rule-analysis-v1";

    private final JdbcTemplate jdbc;

    public RuleAnalysisEvaluationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public EvaluationResult evaluate(String dataVersion, Path output) {
        CompletenessAudit audit = verifyCompleteness(dataVersion);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT a.rule_set_code, a.rule_set_version, "
                + "a.relevance_code AS predicted_relevance, a.sentiment_code AS predicted_sentiment, "
                + "a.content_category_code AS predicted_type, a.business_category_code AS predicted_category, "
                + "a.risk_level_code AS predicted_current, a.potential_risk_level_code AS predicted_potential, "
                + "a.need_manual_review, a.issue_code AS predicted_issue, g.is_relevant AS actual_relevance, "
                + "g.sentiment_code AS actual_sentiment, g.content_type_code AS actual_type, "
                + "g.business_topic_code AS actual_category, g.current_risk_level AS actual_current, "
                + "g.potential_risk_level AS actual_potential, g.need_handling "
                + "FROM content_analysis a JOIN mock_ground_truth g ON g.opinion_id = a.content_id "
                + "AND g.data_version = ? WHERE a.analysis_key = ?", dataVersion, RULE_ANALYSIS_KEY);
        if (rows.isEmpty()) {
            throw new IllegalStateException("Rule analysis must complete before Ground Truth evaluation");
        }
        if (rows.size() != audit.joinedCount()) {
            throw new IllegalStateException("Rule analysis/Ground Truth content alignment is incomplete");
        }

        RelevanceConfusionMatrix relevance = RelevanceConfusionMatrix.fromRows(rows, "predicted_relevance", "actual_relevance");
        Map<String, Double> metrics = new LinkedHashMap<>();
        metrics.put("relevance_accuracy", round(relevance.accuracy()));
        metrics.put("relevance_precision", round(relevance.precision()));
        metrics.put("relevance_recall", round(relevance.recall()));
        metrics.put("relevance_f1", round(relevance.f1()));
        metrics.put("sentiment_macro_f1", macro(rows, "predicted_sentiment", "actual_sentiment"));
        metrics.put("content_type_macro_f1", macro(rows, "predicted_type", "actual_type"));
        metrics.put("business_category_macro_f1", macro(rows, "predicted_category", "actual_category"));
        metrics.put("current_risk_macro_f1", macro(rows, "predicted_current", "actual_current"));
        metrics.put("potential_risk_macro_f1", macro(rows, "predicted_potential", "actual_potential"));
        metrics.put("current_risk_accuracy", accuracy(rows, "predicted_current", "actual_current"));
        metrics.put("potential_risk_accuracy", accuracy(rows, "predicted_potential", "actual_potential"));
        metrics.put("manual_review_accuracy", booleanAccuracy(rows, "need_manual_review", "need_handling"));

        long issueCovered = rows.stream().filter(row -> row.get("predicted_issue") != null).count();
        long unknown = rows.size() - issueCovered;
        metrics.put("issue_code_coverage", round((double) issueCovered / rows.size()));
        metrics.put("unresolved_rate", round((double) unknown / rows.size()));

        EvaluationResult result = new EvaluationResult(
                rows.size(), issueCovered, unknown,
                String.valueOf(rows.get(0).get("rule_set_code")), ((Number) rows.get(0).get("rule_set_version")).intValue(),
                metrics, matrix(rows, "predicted_current", "actual_current"), relevance, audit,
                distribution(rows, "predicted_relevance", true));
        write(output, result);
        return result;
    }

    private CompletenessAudit verifyCompleteness(String dataVersion) {
        long contentCount = count("SELECT COUNT(*) FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ?", dataVersion);
        long groundTruthCount = count("SELECT COUNT(*) FROM mock_ground_truth g JOIN raw_public_opinion r ON r.id = g.opinion_id "
                + "WHERE g.data_version = ? AND r.is_simulated = 1 AND r.data_version = ?", dataVersion, dataVersion);
        long ruleAnalysisCount = count("SELECT COUNT(*) FROM content_analysis a JOIN raw_public_opinion r ON r.id = a.content_id "
                + "WHERE a.analysis_key = ? AND r.is_simulated = 1 AND r.data_version = ?", RULE_ANALYSIS_KEY, dataVersion);
        long joinedCount = count("SELECT COUNT(*) FROM content_analysis a JOIN mock_ground_truth g ON g.opinion_id = a.content_id "
                + "AND g.data_version = ? JOIN raw_public_opinion r ON r.id = a.content_id "
                + "WHERE a.analysis_key = ? AND r.is_simulated = 1 AND r.data_version = ?", dataVersion, RULE_ANALYSIS_KEY, dataVersion);
        if (contentCount == 0 || contentCount != groundTruthCount || contentCount != ruleAnalysisCount || contentCount != joinedCount) {
            throw new IllegalStateException("Expected one Ground Truth and one Rule analysis per simulated content: content="
                    + contentCount + ", groundTruth=" + groundTruthCount + ", rule=" + ruleAnalysisCount + ", joined=" + joinedCount);
        }
        return new CompletenessAudit(contentCount, groundTruthCount, ruleAnalysisCount, joinedCount);
    }

    private long count(String sql, Object... arguments) {
        Long value = jdbc.queryForObject(sql, Long.class, arguments);
        if (value == null) {
            throw new IllegalStateException("Count query returned null");
        }
        return value;
    }

    private double accuracy(List<Map<String, Object>> rows, String predicted, String actual) {
        long correct = 0;
        for (Map<String, Object> row : rows) {
            if (normalize(row.get(predicted)).equals(normalize(row.get(actual)))) {
                correct++;
            }
        }
        return round((double) correct / rows.size());
    }

    private double booleanAccuracy(List<Map<String, Object>> rows, String predicted, String actual) {
        long correct = 0;
        for (Map<String, Object> row : rows) {
            if (RelevanceConfusionMatrix.decode(row.get(predicted), predicted)
                    == RelevanceConfusionMatrix.decode(row.get(actual), actual)) {
                correct++;
            }
        }
        return round((double) correct / rows.size());
    }

    private double macro(List<Map<String, Object>> rows, String predicted, String actual) {
        Set<String> labels = new TreeSet<>();
        for (Map<String, Object> row : rows) {
            labels.add(normalize(row.get(predicted)));
            labels.add(normalize(row.get(actual)));
        }
        double total = 0;
        for (String label : labels) {
            long tp = 0;
            long fp = 0;
            long fn = 0;
            for (Map<String, Object> row : rows) {
                boolean prediction = label.equals(normalize(row.get(predicted)));
                boolean truth = label.equals(normalize(row.get(actual)));
                if (prediction && truth) {
                    tp++;
                } else if (prediction) {
                    fp++;
                } else if (truth) {
                    fn++;
                }
            }
            double precision = tp + fp == 0 ? 0 : (double) tp / (tp + fp);
            double recall = tp + fn == 0 ? 0 : (double) tp / (tp + fn);
            total += precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
        }
        return round(total / labels.size());
    }

    private Map<String, Long> matrix(List<Map<String, Object>> rows, String predicted, String actual) {
        Map<String, Long> output = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            output.merge(normalize(row.get(actual)) + " -> " + normalize(row.get(predicted)), 1L, Long::sum);
        }
        return output;
    }

    private Map<String, Long> distribution(List<Map<String, Object>> rows, String column, boolean relevance) {
        Map<String, Long> output = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            String value = relevance
                    ? (RelevanceConfusionMatrix.decode(row.get(column), column) ? "RELEVANT" : "IRRELEVANT")
                    : normalize(row.get(column));
            output.merge(value, 1L, Long::sum);
        }
        return output;
    }

    private String normalize(Object value) {
        return value == null ? "UNCLASSIFIED" : String.valueOf(value);
    }

    private double round(double value) {
        return Math.round(value * 10000d) / 10000d;
    }

    private void write(Path path, EvaluationResult result) {
        try {
            Files.createDirectories(path.getParent());
            StringBuilder out = new StringBuilder("# Rule Analysis V1 离线评估报告\n\n");
            out.append("- 数据版本：SUNFLOWER_MOCK_DATA_V1\n- 分析版本：rule-analysis-v1\n- 规则集：")
                    .append(result.ruleSetCode()).append(" v").append(result.ruleSetVersion())
                    .append("\n- 规则来源：DEMO_BASELINE（仅用于当前 Demo，尚未经过业务部门正式确认）\n- 样本数：")
                    .append(result.sampleCount()).append("\n- issueCode 覆盖数：").append(result.issueCoveredCount())
                    .append("\n- 未输出 issueCode：").append(result.unresolvedIssueCount()).append("\n\n## 相关性审计\n\n")
                    .append("- 正类定义：`relevant=true`（`RELEVANT`）\n- Ground Truth 对齐数：")
                    .append(result.completenessAudit().groundTruthCount()).append("\n- Rule 分析对齐数：")
                    .append(result.completenessAudit().analysisCount()).append("\n- JOIN 对齐数：")
                    .append(result.completenessAudit().joinedCount()).append("\n- TP：")
                    .append(result.relevanceMatrix().truePositive()).append("\n- FP：")
                    .append(result.relevanceMatrix().falsePositive()).append("\n- TN：")
                    .append(result.relevanceMatrix().trueNegative()).append("\n- FN：")
                    .append(result.relevanceMatrix().falseNegative()).append("\n\n## 相关性预测分布\n\n");
            result.predictedRelevanceDistribution().forEach((key, value) -> out.append("- ").append(key).append("：").append(value).append("\n"));
            out.append("\n## 指标\n\n");
            result.metrics().forEach((key, value) -> out.append("- ").append(key).append("：").append(value).append("\n"));
            out.append("\n## 当前风险混淆矩阵\n\n");
            result.currentRiskMatrix().forEach((key, value) -> out.append("- ").append(key).append("：").append(value).append("\n"));
            out.append("\n## 主要限制\n\n规则仅使用关键词、受控正则和指标增长，不读取 Ground Truth；未确认 issueCode 与部门映射保持为空。\n");
            Files.writeString(path, out.toString());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to write evaluation report", exception);
        }
    }

    public record CompletenessAudit(long contentCount, long groundTruthCount, long analysisCount, long joinedCount) {
    }

    public record EvaluationResult(
            int sampleCount,
            long issueCoveredCount,
            long unresolvedIssueCount,
            String ruleSetCode,
            int ruleSetVersion,
            Map<String, Double> metrics,
            Map<String, Long> currentRiskMatrix,
            RelevanceConfusionMatrix relevanceMatrix,
            CompletenessAudit completenessAudit,
            Map<String, Long> predictedRelevanceDistribution
    ) {
    }
}
