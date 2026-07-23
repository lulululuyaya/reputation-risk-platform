package com.sunflower.reputationrisk.event.aggregation;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class HybridEventAggregatorTest {
    @Test
    void hybridDisabledDoesNotCallEmbeddingOrLlm() {
        EventAggregationProperties props = props();
        props.setHybridEnabled(false);
        CountingEmbedding embedding = new CountingEmbedding(0.99);
        CountingReviewer reviewer = new CountingReviewer(true, 0.9);

        EventAggregationPlan plan = new RuleEventAggregator(props, embedding, reviewer).aggregate(List.of(
                content(1, "COLLECTION", "ISSUE_09", "催收电话频率高影响工作", 0),
                content(2, "COLLECTION", "ISSUE_09", "催收电话频率高影响工作，需要解释", 2)));

        assertThat(plan.events()).hasSize(1);
        assertThat(embedding.calls()).isZero();
        assertThat(reviewer.calls()).isZero();
    }

    @Test
    void embeddingEnabledContributesToAutomaticMergeButIsNotTheOnlyTruth() {
        EventAggregationProperties props = props();
        props.setHybridEnabled(true);
        props.setEmbeddingEnabled(true);
        props.setAutoMergeThreshold(0.78);
        CountingEmbedding embedding = new CountingEmbedding(0.91);

        EventAggregationPlan plan = new RuleEventAggregator(props, embedding, new CountingReviewer(true, 0.9)).aggregate(List.of(
                content(1, "COLLECTION", "ISSUE_09", "协商还款沟通频次争议", 0),
                content(2, "COLLECTION", "ISSUE_09", "协商还款沟通方式存在争议", 3)));

        assertThat(plan.events()).hasSize(1);
        MatchExplanation explanation = plan.events().getFirst().explanations().get(2L);
        assertThat(explanation.embeddingUsed()).isTrue();
        assertThat(explanation.embeddingSimilarity()).isEqualTo(0.91);
        assertThat(explanation.reasons()).contains("EMBEDDING_SIMILARITY_ABOVE_THRESHOLD");
    }

    @Test
    void clearHighScoreCandidateDoesNotCallLlm() {
        EventAggregationProperties props = props();
        props.setHybridEnabled(true);
        props.setLlmReviewEnabled(true);
        CountingReviewer reviewer = new CountingReviewer(true, 0.9);

        EventAggregationContent first = withUrl(content(1, "INTEREST_FEE", "ISSUE_01", "年费争议", 0), "https://same.example/a");
        EventAggregationContent second = withUrl(content(2, "INTEREST_FEE", "ISSUE_01", "年费争议跟进", 10), "https://same.example/a");
        EventAggregationPlan plan = new RuleEventAggregator(props, EventSemanticEmbeddingService.DISABLED, reviewer).aggregate(List.of(first, second));

        assertThat(plan.events()).hasSize(1);
        assertThat(reviewer.calls()).isZero();
        assertThat(plan.events().getFirst().explanations().get(2L).decisionStage()).isEqualTo("AUTO_MERGE");
    }

    @Test
    void greyZoneOnlyMergesWhenLlmConfirmsWithEnoughConfidence() {
        EventAggregationProperties props = props();
        props.setHybridEnabled(true);
        props.setLlmReviewEnabled(true);
        props.setAutoMergeThreshold(0.95);
        props.setAutoSeparateThreshold(0.20);
        props.setGrayZoneLowerBound(0.20);
        props.setGrayZoneUpperBound(0.95);
        CountingReviewer reviewer = new CountingReviewer(true, 0.88);

        EventAggregationPlan plan = new RuleEventAggregator(props, EventSemanticEmbeddingService.DISABLED, reviewer).aggregate(List.of(
                content(1, "REPAYMENT", "ISSUE_24", "线上还款页面提示异常", 0),
                content(2, "REPAYMENT", "ISSUE_24", "还款入口显示错误提示", 8)));

        assertThat(reviewer.calls()).isPositive();
        assertThat(plan.events()).hasSize(1);
        assertThat(plan.events().getFirst().explanations().get(2L).decisionStage()).isEqualTo("LLM_CONFIRMED");
    }

    @Test
    void greyZoneDoesNotMergeWhenLlmUnavailableOrLowConfidence() {
        EventAggregationProperties props = props();
        props.setHybridEnabled(true);
        props.setLlmReviewEnabled(true);
        props.setAutoMergeThreshold(0.95);
        props.setAutoSeparateThreshold(0.20);
        CountingReviewer reviewer = new CountingReviewer(false, 0.3);

        EventAggregationPlan plan = new RuleEventAggregator(props, EventSemanticEmbeddingService.DISABLED, reviewer).aggregate(List.of(
                withRisk(content(1, "REPAYMENT", "ISSUE_24", "线上还款页面提示异常", 0), "MEDIUM", "MEDIUM"),
                withRisk(content(2, "REPAYMENT", "ISSUE_24", "还款入口显示错误提示", 8), "MEDIUM", "MEDIUM")));

        assertThat(reviewer.calls()).isPositive();
        assertThat(plan.events()).isEmpty();
    }

    private EventAggregationProperties props() {
        EventAggregationProperties value = new EventAggregationProperties();
        value.setAggregationKey("hybrid-event-cluster-test");
        value.setTimeWindowHours(72);
        value.setTextSimilarityThreshold(0.40);
        value.setHighTextSimilarityThreshold(0.85);
        value.setSingletonEventMinRiskLevel("HIGH");
        value.validate();
        return value;
    }
    private EventAggregationContent content(long id, String category, String issue, String body, long hour) {
        return new EventAggregationContent(id, body, body, null, "WEIBO", category, issue, "RELEVANT", "MEDIUM", "HIGH", body,
                0.85, 100, 1000, LocalDateTime.of(2026, 7, 1, 0, 0).plusHours(hour), "TEST");
    }
    private EventAggregationContent withUrl(EventAggregationContent source, String url) {
        return new EventAggregationContent(source.contentId(), source.title(), source.body(), url, source.platformCode(), source.businessCategory(),
                source.issueCode(), source.relevanceCode(), source.currentRiskLevel(), source.potentialRiskLevel(), source.coreAppeal(),
                source.confidence(), source.engagement(), source.followerCount(), source.publishedAt(), source.dataVersion());
    }
    private EventAggregationContent withRisk(EventAggregationContent source, String current, String potential) {
        return new EventAggregationContent(source.contentId(), source.title(), source.body(), source.sourceUrl(), source.platformCode(),
                source.businessCategory(), source.issueCode(), source.relevanceCode(), current, potential, source.coreAppeal(),
                source.confidence(), source.engagement(), source.followerCount(), source.publishedAt(), source.dataVersion());
    }

    private static final class CountingEmbedding implements EventSemanticEmbeddingService {
        private final AtomicInteger calls = new AtomicInteger(); private final double score;
        private CountingEmbedding(double score) { this.score = score; }
        @Override public OptionalDouble similarity(EventAggregationContent left, EventAggregationContent right) { calls.incrementAndGet(); return OptionalDouble.of(score); }
        @Override public String modelName() { return "test-embedding"; }
        @Override public boolean enabled() { return true; }
        int calls() { return calls.get(); }
    }

    private static final class CountingReviewer implements EventGreyZoneReviewService {
        private final AtomicInteger calls = new AtomicInteger(); private final boolean same; private final double confidence;
        private CountingReviewer(boolean same, double confidence) { this.same = same; this.confidence = confidence; }
        @Override public Optional<LlmGreyZoneReview> review(EventAggregationContent candidate, EventAggregationContent representative, MatchExplanation explanation) {
            calls.incrementAndGet();
            return Optional.of(new LlmGreyZoneReview(same, confidence, List.of("语义一致"), List.of(), false,
                    "test-model", "test-model-v1", "event-grey-zone-review-v1", 10, null));
        }
        int calls() { return calls.get(); }
    }
}
