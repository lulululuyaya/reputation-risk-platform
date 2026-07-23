package com.sunflower.reputationrisk.event.aggregation;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuleEventAggregatorTest {
    private final EventAggregationProperties properties = properties();

    @Test
    void sameIssueBusinessAndSimilarTextWithinWindowCluster() {
        EventAggregationPlan plan = aggregate(content(1, "INTEREST_FEE", "ISSUE_01", "年费规则与办卡时理解存在差异", 0),
                content(2, "INTEREST_FEE", "ISSUE_01", "年费规则与办卡时理解存在差异，等待官方说明", 12));

        assertThat(plan.events()).hasSize(1);
        assertThat(plan.events().getFirst().members()).extracting(EventAggregationContent::contentId).containsExactly(1L, 2L);
    }

    @Test
    void mediumSingletonsWithDifferentAppealsStayInObservation() {
        EventAggregationPlan plan = aggregate(withRisk(content(1, "COLLECTION_METHOD", null, "催收频率过高影响正常生活", 0), "MEDIUM", "MEDIUM"),
                withRisk(content(2, "COLLECTION_METHOD", null, "协商还款代办收费涉嫌诈骗", 3), "MEDIUM", "MEDIUM"));

        assertThat(plan.events()).isEmpty();
        assertThat(plan.processed()).containsExactly(new ContentProcessResult(1, "SKIPPED", "WATCHING_SINGLETON"),
                new ContentProcessResult(2, "SKIPPED", "WATCHING_SINGLETON"));
    }

    @Test
    void sameSourceUrlClustersAcrossPlatformsEvenWhenCategoriesDiffer() {
        EventAggregationContent first = content(1, "INTEREST_FEE", "ISSUE_01", "年费争议说明", 0);
        EventAggregationContent second = content(2, "CARD_MARKETING", "ISSUE_02", "完全不同的转载文本", 100);
        first = withUrl(first, "https://source.example/post/1", "WEIBO");
        second = withUrl(second, "https://source.example/post/1", "ZHIHU");

        assertThat(aggregate(first, second).events()).hasSize(1);
    }

    @Test
    void irrelevantContentIsSkippedAndNeverCreatesAnEvent() {
        EventAggregationContent irrelevant = new EventAggregationContent(9, "无关宣传", "活动介绍", null, "WEIBO", null, null,
                "IRRELEVANT", "LOW", "LOW", null, 0.9, 0, 0, LocalDateTime.of(2026, 7, 1, 0, 0), "V1");
        EventAggregationPlan plan = aggregate(irrelevant);

        assertThat(plan.events()).isEmpty();
        assertThat(plan.processed()).containsExactly(new ContentProcessResult(9, "SKIPPED", "IRRELEVANT_CONTENT"));
    }

    @Test
    void missingBusinessAndIssueNeedHighTextSimilarityOtherwiseRemainSingleton() {
        EventAggregationContent first = content(1, null, null, "客服系统发生异常无法还款", 0);
        EventAggregationContent second = content(2, null, null, "客服系统发生异常无法还款", 100);
        EventAggregationContent unrelated = withRisk(content(3, null, null, "信用卡权益活动介绍", 101), "LOW", "MEDIUM");

        EventAggregationPlan plan = aggregate(first, second, unrelated);
        assertThat(plan.events()).hasSize(1);
        assertThat(plan.processed()).contains(new ContentProcessResult(3, "SKIPPED", "WATCHING_SINGLETON"));
    }

    @Test
    void highRiskSingletonImmediatelyCreatesReviewableEvent() {
        EventAggregationPlan plan = aggregate(withRisk(content(1, "DATA_LEAK", "ISSUE_02", "身份证照片泄露并持续传播", 0), "HIGH", "CRITICAL"));

        assertThat(plan.events()).hasSize(1);
        assertThat(plan.events().getFirst().members()).extracting(EventAggregationContent::contentId).containsExactly(1L);
        assertThat(plan.processed()).containsExactly(new ContentProcessResult(1, "AGGREGATED", null));
    }

    @Test
    void lowOrMediumSingletonWaitsUntilSimilarSecondContentAppears() {
        EventAggregationPlan singleton = aggregate(withRisk(content(1, "REPAYMENT_POLICY", "ISSUE_03", "还款规则不清楚需要解释", 0), "LOW", "MEDIUM"));
        assertThat(singleton.events()).isEmpty();
        assertThat(singleton.processed()).containsExactly(new ContentProcessResult(1, "SKIPPED", "WATCHING_SINGLETON"));

        EventAggregationPlan promoted = aggregate(withRisk(content(1, "REPAYMENT_POLICY", "ISSUE_03", "还款规则不清楚需要解释", 0), "LOW", "MEDIUM"),
                withRisk(content(2, "REPAYMENT_POLICY", "ISSUE_03", "还款规则不清楚需要解释，第二位用户也遇到", 3), "LOW", "MEDIUM"));
        assertThat(promoted.events()).hasSize(1);
        assertThat(promoted.events().getFirst().members()).extracting(EventAggregationContent::contentId).containsExactly(1L, 2L);
    }

    @Test
    void sortingInputDifferentlyProducesSameFingerprintsAndMembers() {
        List<EventAggregationContent> input = List.of(content(3, "INTEREST_FEE", "ISSUE_01", "年费规则争议等待说明", 4),
                content(1, "INTEREST_FEE", "ISSUE_01", "年费规则争议", 0), content(2, "DATA_LEAK", "ISSUE_02", "信息泄露风险", 1));
        EventAggregationPlan first = new RuleEventAggregator(properties).aggregate(input);
        EventAggregationPlan second = new RuleEventAggregator(properties).aggregate(List.of(input.get(2), input.get(1), input.get(0)));

        assertThat(first.events()).extracting(EventClusterPlan::fingerprint).containsExactlyElementsOf(second.events().stream().map(EventClusterPlan::fingerprint).toList());
        assertThat(first.events().stream().map(event -> event.members().stream().map(EventAggregationContent::contentId).toList()).toList())
                .isEqualTo(second.events().stream().map(event -> event.members().stream().map(EventAggregationContent::contentId).toList()).toList());
    }

    private EventAggregationPlan aggregate(EventAggregationContent... content) { return new RuleEventAggregator(properties).aggregate(List.of(content)); }
    private EventAggregationContent content(long id, String category, String issue, String body, long hour) {
        return new EventAggregationContent(id, body, body, null, "WEIBO", category, issue, "RELEVANT", "MEDIUM", "HIGH", body,
                0.8, 10, 100, LocalDateTime.of(2026, 7, 1, 0, 0).plusHours(hour), "V1");
    }
    private EventAggregationContent withUrl(EventAggregationContent source, String url, String platform) {
        return new EventAggregationContent(source.contentId(), source.title(), source.body(), url, platform, source.businessCategory(), source.issueCode(),
                source.relevanceCode(), source.currentRiskLevel(), source.potentialRiskLevel(), source.coreAppeal(), source.confidence(), source.engagement(),
                source.followerCount(), source.publishedAt(), source.dataVersion());
    }
    private EventAggregationContent withRisk(EventAggregationContent source, String currentRisk, String potentialRisk) {
        return new EventAggregationContent(source.contentId(), source.title(), source.body(), source.sourceUrl(), source.platformCode(), source.businessCategory(),
                source.issueCode(), source.relevanceCode(), currentRisk, potentialRisk, source.coreAppeal(), source.confidence(), source.engagement(),
                source.followerCount(), source.publishedAt(), source.dataVersion());
    }
    private EventAggregationProperties properties() {
        EventAggregationProperties value = new EventAggregationProperties();
        value.setAggregationKey("rule-event-cluster-v2");
        value.setTimeWindowHours(72); value.setTextSimilarityThreshold(0.65); value.setHighTextSimilarityThreshold(0.85);
        value.validate(); return value;
    }
}
