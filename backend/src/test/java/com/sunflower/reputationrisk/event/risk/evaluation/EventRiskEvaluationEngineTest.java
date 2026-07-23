package com.sunflower.reputationrisk.event.risk.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class EventRiskEvaluationEngineTest {
    private final EventRiskEvaluationEngine engine = new EventRiskEvaluationEngine();

    @Test void aggregatesDoubleMemberFixtureByHighestSeverityAndCalculatesMetrics() {
        EventRiskEvaluationCase dual = event("EVT-DOUBLE", "HIGH", "HIGH", "0.90", "0.80", List.of(
                member(1060, "MEDIUM", "LOW"), member(1082, "HIGH", "CRITICAL")));
        EventRiskEvaluationCase single = event("EVT-SINGLE", "LOW", "MEDIUM", "0.40", "0.50", List.of(member(1100, "LOW", "MEDIUM")));
        EventRiskEvaluationReport report = engine.evaluate(List.of(dual, single));
        assertThat(report.currentRisk().evaluatedCount()).isEqualTo(2);
        assertThat(report.currentRisk().accuracy()).isEqualByComparingTo("1.000000");
        assertThat(report.potentialRisk().ordinalMae()).isEqualByComparingTo("0.500000");
        assertThat(report.memberGroups().get("CURRENT_MULTI_MEMBER").evaluatedCount()).isEqualTo(1);
        assertThat(report.invalidLabelCount()).isZero();
    }

    @Test void recordsInvalidAndMissingLabelsWithoutSilentlyCorrectingThem() {
        EventRiskEvaluationCase invalid = event("EVT-INVALID", "LOW", "LOW", "0.1", "0.1", List.of(member(1060, "URGENT", "LOW")));
        EventRiskEvaluationCase missing = event("EVT-MISSING", "LOW", "LOW", "0.3", "0.3", List.of(member(1082, null, "")));
        EventRiskEvaluationReport report = engine.evaluate(List.of(invalid, missing));
        assertThat(report.currentRisk().evaluatedCount()).isZero();
        assertThat(report.invalidLabelCount()).isEqualTo(1);
        assertThat(report.missingLabelCount()).isEqualTo(2);
    }

    @Test void writesFixtureOnlyJsonAndMarkdownReports() {
        EventRiskEvaluationReport report = engine.evaluate(List.of(event("EVT-1", "HIGH", "LOW", "0.8", "0.7", List.of(member(1060, "HIGH", "LOW")))));
        EventRiskEvaluationReportWriter writer = new EventRiskEvaluationReportWriter(new ObjectMapper());
        assertThat(writer.json(report)).contains("currentRisk", "confusionMatrix");
        assertThat(writer.markdown(report)).contains("fixture only", "Macro F1");
    }

    private EventRiskEvaluationCase event(String eventId, String current, String potential, String confidence, String completeness,
                                          List<PrimaryContentGroundTruth> members) {
        return new EventRiskEvaluationCase(eventId, current, potential, new BigDecimal(confidence), new BigDecimal(completeness), members);
    }
    private PrimaryContentGroundTruth member(long id, String current, String potential) { return new PrimaryContentGroundTruth(id, current, potential); }
}
