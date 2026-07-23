package com.sunflower.reputationrisk.event.risk.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Fixture-only report serializer; callers decide where, if anywhere, a report is persisted. */
public final class EventRiskEvaluationReportWriter {
    private final ObjectMapper json;
    public EventRiskEvaluationReportWriter(ObjectMapper json) { this.json = json; }
    public String json(EventRiskEvaluationReport report) {
        try { return json.writerWithDefaultPrettyPrinter().writeValueAsString(report); }
        catch (Exception exception) { throw new IllegalStateException("evaluation report JSON serialization failed", exception); }
    }
    public String markdown(EventRiskEvaluationReport report) {
        return "# Event Risk Evaluation (fixture only)\n\n"
                + "| Metric | Current | Potential |\n| --- | ---: | ---: |\n"
                + row("Evaluated", report.currentRisk().evaluatedCount(), report.potentialRisk().evaluatedCount())
                + row("Accuracy", report.currentRisk().accuracy(), report.potentialRisk().accuracy())
                + row("Macro F1", report.currentRisk().macroF1(), report.potentialRisk().macroF1())
                + row("Weighted F1", report.currentRisk().weightedF1(), report.potentialRisk().weightedF1())
                + row("Ordinal MAE", report.currentRisk().ordinalMae(), report.potentialRisk().ordinalMae())
                + row("High/Critical Recall", report.currentRisk().highOrCriticalRecall(), report.potentialRisk().highOrCriticalRecall())
                + "\nInvalid labels: " + report.invalidLabelCount() + "; missing labels: " + report.missingLabelCount() + ".\n";
    }
    private String row(String name, Object current, Object potential) { return "| " + name + " | " + value(current) + " | " + value(potential) + " |\n"; }
    private String value(Object value) { return value == null ? "null" : String.valueOf(value); }
}
