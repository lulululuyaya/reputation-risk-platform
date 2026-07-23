package com.sunflower.reputationrisk.event.risk.scoring;

import com.sunflower.reputationrisk.event.risk.fingerprint.RiskInputFingerprintCalculator;
import com.sunflower.reputationrisk.event.risk.feature.MetricTrendCalculator;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.*;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentResult;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import static com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.*;
import static org.assertj.core.api.Assertions.assertThat;

class EventRiskScoringEngineTest {
    private final EventRiskScoringEngine engine = new EventRiskScoringEngine();
    private final LocalDateTime assessmentTime = LocalDateTime.of(2026, 7, 22, 12, 0);

    @Test
    void calculatesCompleteCandidateBaselineWithLlmPriorityAndTraceableEvidence() {
        EventRiskAssessmentResult result = engine.assess(completeInput());

        assertThat(result.currentRisk().score()).isNotNull();
        assertThat(result.potentialRisk().score()).isNotNull();
        assertThat(result.currentRisk().availableWeight()).isEqualByComparingTo("0.85");
        assertThat(result.potentialRisk().availableWeight()).isEqualByComparingTo("0.85");
        assertThat(result.completeness().overall()).isEqualByComparingTo("0.85");
        assertThat(result.analysisSource()).isEqualTo(AnalysisSource.LLM_SUCCESS);
        assertThat(result.trend().direction()).isEqualTo(TrendDirection.RAPIDLY_RISING);
        assertThat(result.factorContributions()).filteredOn(value -> value.factorCode().equals("EVIDENCE_RELIABILITY") || value.factorCode().equals("HISTORICAL_SIMILARITY"))
                .allSatisfy(value -> { assertThat(value.available()).isFalse(); assertThat(value.rawScore()).isNull(); });
        assertThat(result.evidence()).extracting(EventRiskAssessmentResult.RiskEvidence::referenceId).contains("11060", "11082", "501", "502");
    }

    @Test
    void resolvesEveryRiskLevelBoundary() {
        RiskLevelResolver resolver = new RiskLevelResolver();
        assertThat(resolver.resolve(new BigDecimal("0"))).isEqualTo(RiskLevel.LOW);
        assertThat(resolver.resolve(new BigDecimal("39.99"))).isEqualTo(RiskLevel.LOW);
        assertThat(resolver.resolve(new BigDecimal("40"))).isEqualTo(RiskLevel.MEDIUM);
        assertThat(resolver.resolve(new BigDecimal("60"))).isEqualTo(RiskLevel.HIGH);
        assertThat(resolver.resolve(new BigDecimal("80"))).isEqualTo(RiskLevel.CRITICAL);
        assertThat(resolver.resolve(new BigDecimal("100"))).isEqualTo(RiskLevel.CRITICAL);
    }

    @Test
    void keepsMissingFeaturesNullAndNeverDividesByZero() {
        EventRiskAssessmentInput input = new EventRiskAssessmentInput(77, assessmentTime, "event-risk-baseline-v1", "event-risk-rule-v1", "rule-event-cluster-v1", "abc", List.of(member(1060, "WEIBO", assessmentTime.minusHours(1), null)), List.of(), List.of(), List.of(), false);
        EventRiskAssessmentResult result = engine.assess(input);

        assertThat(result.currentRisk().score()).isNotNull(); // impact scope remains observable from PRIMARY_CONTENT.
        assertThat(result.potentialRisk().score()).isNotNull(); // one observed platform is a valid zero spread signal.
        assertThat(result.trend().direction()).isEqualTo(TrendDirection.INSUFFICIENT_DATA);
        assertThat(result.confidence()).isLessThan(new BigDecimal("0.20"));
        assertThat(result.factorContributions()).filteredOn(value -> !value.available()).allSatisfy(value -> assertThat(value.normalizedWeight()).isNull());
    }

    @Test
    void keepsPositiveOrIrrelevantHighReachContentOutOfRiskDisposal() {
        PrimaryContentMember member = member(1060, "WEIBO", assessmentTime.minusHours(2),
                new PublisherInput(801, 1_000_000L, "KOL", true, assessmentTime.minusHours(2)));
        EventRiskAssessmentInput input = new EventRiskAssessmentInput(88, assessmentTime, "event-risk-baseline-v1", "event-risk-rule-v1", "v2", "positive",
                List.of(member), List.of(new ContentAnalysisCandidate(501, 1060, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(1),
                        new BigDecimal("25"), "LOW", new BigDecimal("0.95"), Set.of(), "POSITIVE", true, false, "positive")),
                List.of(new MetricSnapshotInput(1, 1060, assessmentTime.minusHours(1), 10_000, 10_000, 10_000, 10_000, 10_000)), List.of(), true);

        EventRiskAssessmentResult result = engine.assess(input);

        assertThat(result.currentRisk().level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.potentialRisk().level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.factorContributions()).filteredOn(value -> Set.of("CURRENT_HEAT", "IMPACT_SCOPE", "PUBLISHER_INFLUENCE", "MEDIA_KOL_INVOLVEMENT").contains(value.factorCode()))
                .allSatisfy(value -> assertThat(value.rawScore()).isEqualByComparingTo(BigDecimal.ZERO));
        assertThat(result.degradationReasons()).contains("NON_DISPOSAL_POSITIVE_OR_IRRELEVANT_CONTENT");
    }

    @Test
    void doesNotLetOneRuleFallbackOverrideAnOtherwiseNonNegativeEvent() {
        List<PrimaryContentMember> members = List.of(
                member(1060, "WEIBO", assessmentTime.minusHours(4), null), member(1061, "WEIBO", assessmentTime.minusHours(3), null),
                member(1062, "WEIBO", assessmentTime.minusHours(2), null), member(1063, "WEIBO", assessmentTime.minusHours(1), null));
        EventRiskAssessmentInput input = new EventRiskAssessmentInput(89, assessmentTime, "event-risk-baseline-v1", "event-risk-rule-v1", "v2", "mixed",
                members, List.of(
                        new ContentAnalysisCandidate(501, 1060, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(3), new BigDecimal("15"), "LOW", ONE, Set.of(), "NEUTRAL", true, false, "a"),
                        new ContentAnalysisCandidate(502, 1061, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(2), new BigDecimal("15"), "LOW", ONE, Set.of(), "POSITIVE", true, false, "b"),
                        new ContentAnalysisCandidate(503, 1062, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(1), new BigDecimal("15"), "LOW", ONE, Set.of(), "NEUTRAL", true, false, "c"),
                        new ContentAnalysisCandidate(504, 1063, "rule-analysis-v1", "SUCCESS", assessmentTime.minusHours(1), new BigDecimal("65"), "HIGH", ONE, Set.of(), "NEGATIVE", true, false, "d")),
                List.of(new MetricSnapshotInput(1, 1060, assessmentTime.minusHours(1), 10_000, 10_000, 10_000, 10_000, 10_000)), List.of(), true);

        EventRiskAssessmentResult result = engine.assess(input);

        assertThat(result.currentRisk().level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.degradationReasons()).contains("NON_DISPOSAL_POSITIVE_OR_IRRELEVANT_CONTENT");
    }

    @Test
    void selectsRuleOnlyWhenNoSuccessfulLlmExistsAndLowersConfidence() {
        EventRiskAssessmentInput input = completeInput();
        EventRiskAssessmentInput ruleOnly = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), input.aggregationKey(), input.aggregationFingerprint(), input.primaryMembers(),
                input.analysisCandidates().stream().filter(value -> !value.analysisKey().equals("llm-analysis-v1")).toList(), input.metricSnapshots(), input.propagationRelations(), input.propagationSourceObserved());
        EventRiskAssessmentResult result = engine.assess(ruleOnly);

        assertThat(result.analysisSource()).isEqualTo(AnalysisSource.RULE_FALLBACK);
        assertThat(result.confidence()).isLessThan(engine.assess(input).confidence());
    }

    @Test
    void filtersFutureInputsAndDetectsCounterResetsWithoutClaimingDecline() {
        EventRiskAssessmentInput input = completeInput();
        EventRiskAssessmentInput withFuture = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), input.aggregationKey(), input.aggregationFingerprint(), input.primaryMembers(),
                concat(input.analysisCandidates(), new ContentAnalysisCandidate(999, 1060, "llm-analysis-v1", "SUCCESS", assessmentTime.plusMinutes(1), new BigDecimal("100"), "CRITICAL", ONE, Set.of("FUTURE"), "NEGATIVE", true, true, "future")),
                concat(input.metricSnapshots(), new MetricSnapshotInput(999, 1060, assessmentTime.plusMinutes(1), 9_999, 0, 0, 0, 0)), input.propagationRelations(), true);
        assertThat(engine.assess(withFuture).inputFingerprint()).isEqualTo(engine.assess(input).inputFingerprint());
        assertThat(engine.assess(withFuture).currentRisk().score()).isEqualByComparingTo(engine.assess(input).currentRisk().score());

        EventRiskAssessmentInput reset = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), input.aggregationKey(), input.aggregationFingerprint(), input.primaryMembers(), input.analysisCandidates(),
                List.of(new MetricSnapshotInput(1, 1060, assessmentTime.minusHours(2), 100, 0, 0, 0, 0), new MetricSnapshotInput(2, 1060, assessmentTime.minusHours(1), 10, 0, 0, 0, 0)), input.propagationRelations(), true);
        assertThat(engine.assess(reset).trend().direction()).isEqualTo(TrendDirection.INSUFFICIENT_DATA);
        assertThat(engine.assess(reset).trend().counterResetDetected()).isTrue();
    }

    @Test
    void canonicalFingerprintIsOrderIndependentButChangesForBusinessInputsAndRuleVersion() {
        EventRiskAssessmentInput input = completeInput();
        EventRiskAssessmentInput reordered = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), input.aggregationKey(), input.aggregationFingerprint(),
                List.of(input.primaryMembers().get(1), input.primaryMembers().get(0)), List.of(input.analysisCandidates().get(2), input.analysisCandidates().get(1), input.analysisCandidates().get(0)),
                input.metricSnapshots().reversed(), input.propagationRelations().reversed(), true);
        RiskInputFingerprintCalculator calculator = new RiskInputFingerprintCalculator();
        assertThat(calculator.calculate(reordered)).isEqualTo(calculator.calculate(input));

        EventRiskAssessmentInput changed = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), "event-risk-rule-v2", input.aggregationKey(), input.aggregationFingerprint(), input.primaryMembers(), input.analysisCandidates(), input.metricSnapshots(), input.propagationRelations(), true);
        assertThat(calculator.calculate(changed)).isNotEqualTo(calculator.calculate(input));
        ContentAnalysisCandidate original = input.analysisCandidates().getFirst();
        ContentAnalysisCandidate altered = new ContentAnalysisCandidate(original.analysisId(), original.contentId(), original.analysisKey(), original.analysisStatus(), original.analyzedAt(), new BigDecimal("71"), original.currentRiskLevel(), original.confidence(), original.riskTypeCodes(), original.sentimentCode(), original.hasTraceableEvidence(), original.mediaInvolved(), original.resultJsonSha256());
        EventRiskAssessmentInput changedAnalysis = new EventRiskAssessmentInput(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), input.aggregationKey(), input.aggregationFingerprint(), input.primaryMembers(), concat(input.analysisCandidates().subList(1, input.analysisCandidates().size()), altered), input.metricSnapshots(), input.propagationRelations(), true);
        assertThat(calculator.calculate(changedAnalysis)).isNotEqualTo(calculator.calculate(input));
        assertThat(calculator.canonicalSnapshot(input)).isEqualTo(calculator.canonicalSnapshot(input));
    }

    @Test
    void identifiesSecondaryOutbreakFromEventLevelGrowthRatesWithoutCounterReset() {
        MetricTrendCalculator calculator = new MetricTrendCalculator();
        var trend = calculator.calculate(Set.of(1060L), List.of(
                new MetricSnapshotInput(1, 1060, assessmentTime.minusHours(8), 100, 0, 0, 0, 0),
                new MetricSnapshotInput(2, 1060, assessmentTime.minusHours(6), 150, 0, 0, 0, 0),
                new MetricSnapshotInput(3, 1060, assessmentTime.minusHours(3), 160, 0, 0, 0, 0),
                new MetricSnapshotInput(4, 1060, assessmentTime.minusHours(1), 250, 0, 0, 0, 0)), assessmentTime, EventRiskScoringPolicy.eventRiskRuleV1());
        assertThat(trend.direction()).isEqualTo(TrendDirection.SECONDARY_OUTBREAK);
    }

    private EventRiskAssessmentInput completeInput() {
        PrimaryContentMember first = member(1060, "WEIBO", assessmentTime.minusHours(6), new PublisherInput(801, 1_000_000L, "KOL", true, assessmentTime.minusHours(6)));
        PrimaryContentMember second = member(1082, "ZHIHU", assessmentTime.minusHours(2), new PublisherInput(802, 100L, "GENERAL_USER", false, assessmentTime.minusHours(2)));
        return new EventRiskAssessmentInput(47, assessmentTime, "event-risk-baseline-v1", "event-risk-rule-v1", "rule-event-cluster-v1", "fingerprint", List.of(first, second),
                List.of(new ContentAnalysisCandidate(501, 1060, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(5), new BigDecimal("70"), "HIGH", new BigDecimal("0.90"), Set.of("DATA_SECURITY", "CONSUMER_RIGHTS"), "NEUTRAL", true, false, "a"),
                        new ContentAnalysisCandidate(502, 1082, "llm-analysis-v1", "SUCCESS", assessmentTime.minusHours(1), new BigDecimal("80"), "CRITICAL", new BigDecimal("0.80"), Set.of("DATA_SECURITY", "FUND_SECURITY"), "NEGATIVE", true, true, "b"),
                        new ContentAnalysisCandidate(503, 1060, "rule-analysis-v1", "SUCCESS", assessmentTime.minusMinutes(30), new BigDecimal("100"), "CRITICAL", new BigDecimal("0.99"), Set.of("IGNORED"), "NEGATIVE", true, true, "c")),
                List.of(new MetricSnapshotInput(1, 1060, assessmentTime.minusHours(4), 10, 0, 0, 0, 0), new MetricSnapshotInput(2, 1082, assessmentTime.minusHours(4), 10, 0, 0, 0, 0),
                        new MetricSnapshotInput(3, 1060, assessmentTime.minusHours(2), 25, 0, 0, 0, 0), new MetricSnapshotInput(4, 1082, assessmentTime.minusHours(2), 20, 0, 0, 0, 0),
                        new MetricSnapshotInput(5, 1060, assessmentTime.minusHours(1), 45, 0, 0, 0, 0), new MetricSnapshotInput(6, 1082, assessmentTime.minusHours(1), 35, 0, 0, 0, 0)),
                List.of(new PropagationRelationInput(701, 1060, 1082, "REPOST", assessmentTime.minusHours(1))), true);
    }
    private PrimaryContentMember member(long id, String platform, LocalDateTime time, PublisherInput publisher) { return new PrimaryContentMember(id + 10_000, id, platform, time, time, publisher); }
    private static <T> List<T> concat(List<T> values, T extra) { java.util.ArrayList<T> result = new java.util.ArrayList<>(values); result.add(extra); return result; }
    private static final BigDecimal ONE = BigDecimal.ONE;
}
