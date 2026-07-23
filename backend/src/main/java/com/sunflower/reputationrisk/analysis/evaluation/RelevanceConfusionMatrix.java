package com.sunflower.reputationrisk.analysis.evaluation;

import java.util.List;
import java.util.Map;

/**
 * Auditable binary relevance metrics. The positive class is explicitly {@code relevant=true}.
 * Missing values are invalid evaluation data and must never be silently treated as false.
 */
public record RelevanceConfusionMatrix(
        long truePositive,
        long falsePositive,
        long trueNegative,
        long falseNegative
) {
    public static RelevanceConfusionMatrix fromRows(
            List<Map<String, Object>> rows,
            String predictedColumn,
            String actualColumn
    ) {
        long tp = 0;
        long fp = 0;
        long tn = 0;
        long fn = 0;
        for (Map<String, Object> row : rows) {
            boolean predicted = decode(row.get(predictedColumn), predictedColumn);
            boolean actual = decode(row.get(actualColumn), actualColumn);
            if (predicted && actual) {
                tp++;
            } else if (predicted) {
                fp++;
            } else if (actual) {
                fn++;
            } else {
                tn++;
            }
        }
        return new RelevanceConfusionMatrix(tp, fp, tn, fn);
    }

    public long total() {
        return truePositive + falsePositive + trueNegative + falseNegative;
    }

    public long predictedRelevantCount() {
        return truePositive + falsePositive;
    }

    public long predictedIrrelevantCount() {
        return trueNegative + falseNegative;
    }

    public long actualRelevantCount() {
        return truePositive + falseNegative;
    }

    public long actualIrrelevantCount() {
        return trueNegative + falsePositive;
    }

    public double accuracy() {
        return total() == 0 ? 0 : (double) (truePositive + trueNegative) / total();
    }

    public double precision() {
        long denominator = truePositive + falsePositive;
        return denominator == 0 ? 0 : (double) truePositive / denominator;
    }

    public double recall() {
        long denominator = truePositive + falseNegative;
        return denominator == 0 ? 0 : (double) truePositive / denominator;
    }

    public double f1() {
        double precision = precision();
        double recall = recall();
        return precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
    }

    /** Accept the JDBC Boolean/Number representations and explicit relevance codes only. */
    public static boolean decode(Object value, String column) {
        if (value == null) {
            throw new IllegalStateException("NULL relevance value in " + column + " cannot be evaluated as false");
        }
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (value instanceof Number number) {
            int numericValue = number.intValue();
            if (numericValue == 0 || numericValue == 1) {
                return numericValue == 1;
            }
        }
        if (value instanceof String stringValue) {
            return switch (stringValue.trim()) {
                case "RELEVANT", "true", "TRUE", "1" -> true;
                case "IRRELEVANT", "false", "FALSE", "0" -> false;
                default -> throw new IllegalStateException("Unsupported relevance value in " + column);
            };
        }
        throw new IllegalStateException("Unsupported relevance value type in " + column);
    }
}
