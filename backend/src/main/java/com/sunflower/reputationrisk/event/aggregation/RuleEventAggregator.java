package com.sunflower.reputationrisk.event.aggregation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Conservative deterministic clusterer: a category alone can never create a match. */
class RuleEventAggregator {
    private final EventAggregationProperties properties;
    private final ChineseTextSimilarity similarity = new ChineseTextSimilarity();
    private final EventFingerprintGenerator fingerprints = new EventFingerprintGenerator();

    RuleEventAggregator(EventAggregationProperties properties) { this.properties = Objects.requireNonNull(properties); }

    EventAggregationPlan aggregate(List<EventAggregationContent> input) {
        List<EventAggregationContent> sorted = input.stream().sorted(Comparator.comparing(EventAggregationContent::publishedAt)
                .thenComparingLong(EventAggregationContent::contentId)).toList();
        Map<Long, ContentProcessResult> terminalSkips = new LinkedHashMap<>();
        List<MutableCluster> clusters = new ArrayList<>();
        int validAnalyses = 0;
        for (EventAggregationContent content : sorted) {
            // A SUCCESS M2 result is valid input even when it classifies the content as irrelevant.
            // The latter must still be auditable as a deliberate M3 skip.
            validAnalyses++;
            if (!content.relevant()) { terminalSkips.put(content.contentId(), new ContentProcessResult(content.contentId(), "SKIPPED", "IRRELEVANT_CONTENT")); continue; }
            if (content.emptyText()) { terminalSkips.put(content.contentId(), new ContentProcessResult(content.contentId(), "SKIPPED", "EMPTY_CONTENT")); continue; }
            ClusterMatch best = findBestCluster(content, clusters);
            if (best == null) clusters.add(new MutableCluster(content));
            else best.cluster().add(content, best.explanation());
        }
        List<EventClusterPlan> plans = clusters.stream().filter(this::emitsEvent).map(this::toPlan).toList();
        Set<Long> emittedContentIds = plans.stream().flatMap(event -> event.members().stream()).map(EventAggregationContent::contentId)
                .collect(Collectors.toCollection(HashSet::new));
        List<ContentProcessResult> processed = new ArrayList<>();
        for (EventAggregationContent content : sorted) {
            ContentProcessResult skip = terminalSkips.get(content.contentId());
            if (skip != null) processed.add(skip);
            else if (emittedContentIds.contains(content.contentId())) processed.add(new ContentProcessResult(content.contentId(), "AGGREGATED", null));
            else processed.add(new ContentProcessResult(content.contentId(), "SKIPPED", "WATCHING_SINGLETON"));
        }
        return new EventAggregationPlan(plans, List.copyOf(processed), input.size(), validAnalyses);
    }

    private ClusterMatch findBestCluster(EventAggregationContent candidate, List<MutableCluster> clusters) {
        return clusters.stream().map(cluster -> new ClusterMatch(cluster, match(candidate, cluster)))
                .filter(match -> match.explanation() != null)
                .sorted(Comparator.comparingDouble((ClusterMatch value) -> value.explanation().score()).reversed()
                        .thenComparing(value -> value.cluster().firstSeen()).thenComparingLong(value -> value.cluster().firstContentId()))
                .findFirst().orElse(null);
    }

    private MatchExplanation match(EventAggregationContent candidate, MutableCluster cluster) {
        MatchExplanation best = null;
        for (EventAggregationContent member : cluster.members) {
            MatchExplanation current = compare(candidate, member);
            if (current != null && (best == null || current.score() > best.score())) best = current;
        }
        return best;
    }

    private MatchExplanation compare(EventAggregationContent candidate, EventAggregationContent member) {
        boolean sameUrl = text(candidate.sourceUrl()) && candidate.sourceUrl().equals(member.sourceUrl());
        boolean sameIssue = text(candidate.issueCode()) && candidate.issueCode().equals(member.issueCode());
        boolean sameBusiness = text(candidate.businessCategory()) && candidate.businessCategory().equals(member.businessCategory());
        double textScore = similarity.score(candidate.comparableText(), member.comparableText());
        long hours = Math.abs(Duration.between(candidate.publishedAt(), member.publishedAt()).toHours());
        boolean withinWindow = hours <= properties.getTimeWindowHours();
        List<String> reasons = new ArrayList<>();
        if (sameUrl) reasons.add("SAME_SOURCE_URL");
        if (sameIssue) reasons.add("ISSUE_CODE_MATCH");
        if (sameBusiness) reasons.add("BUSINESS_CATEGORY_MATCH");
        if (textScore >= properties.getTextSimilarityThreshold()) reasons.add("TEXT_SIMILARITY_ABOVE_THRESHOLD");
        if (withinWindow) reasons.add("WITHIN_TIME_WINDOW");

        boolean strongIssueMatch = sameIssue && sameBusiness;
        boolean highTextMatch = textScore >= properties.getHighTextSimilarityThreshold();
        boolean businessTextMatch = sameBusiness && textScore >= properties.getTextSimilarityThreshold() && withinWindow;
        boolean allowed = sameUrl || strongIssueMatch || highTextMatch || businessTextMatch;
        if (properties.isRequireBusinessMatch() && !sameBusiness && !sameUrl && !highTextMatch && !strongIssueMatch) allowed = false;
        if (!withinWindow && !sameUrl && !highTextMatch) allowed = false;
        if (!allowed) return null;
        double score = sameUrl ? 1d : Math.min(0.99d, (strongIssueMatch ? 0.55d : 0d) + (sameBusiness ? 0.2d : 0d)
                + (textScore * 0.25d) + (withinWindow ? 0.05d : 0d));
        return new MatchExplanation(score, sameIssue, sameBusiness, textScore, hours, sameUrl, List.copyOf(reasons));
    }

    private EventClusterPlan toPlan(MutableCluster cluster) {
        List<EventAggregationContent> members = cluster.members.stream().sorted(Comparator.comparingLong(EventAggregationContent::contentId)).toList();
        EventAggregationContent representative = members.stream().sorted(representativeOrder()).findFirst().orElseThrow();
        String category = dominant(members, EventAggregationContent::businessCategory, representative.businessCategory());
        String issue = dominant(members, EventAggregationContent::issueCode, representative.issueCode());
        String currentRisk = members.stream().map(EventAggregationContent::currentRiskLevel).reduce("LOW", RiskLevelOrder::max);
        String potentialRisk = members.stream().map(EventAggregationContent::potentialRiskLevel).reduce("LOW", RiskLevelOrder::max);
        String fingerprint = fingerprints.generate(properties.getAggregationKey(), members.stream().map(EventAggregationContent::contentId).toList());
        String title = limit(text(representative.title()) ? representative.title() : category + "舆情事件", 180);
        String appeal = text(representative.coreAppeal()) ? representative.coreAppeal() : limit(representative.body(), 180);
        String summary = limit("规则聚合：" + category + "；成员数=" + members.size() + "；代表诉求=" + appeal, 500);
        LocalDateTime start = members.stream().map(EventAggregationContent::publishedAt).min(Comparator.naturalOrder()).orElseThrow();
        LocalDateTime end = members.stream().map(EventAggregationContent::publishedAt).max(Comparator.naturalOrder()).orElseThrow();
        return new EventClusterPlan(members, representative, fingerprint, title, summary, category == null ? "UNCLASSIFIED" : category,
                issue, currentRisk, potentialRisk, start, end, Map.copyOf(cluster.explanations));
    }

    private boolean emitsEvent(MutableCluster cluster) {
        if (cluster.members.size() >= 2) return true;
        if (!properties.isAllowSingletonEvent()) return false;
        String maxRisk = cluster.members.stream()
                .map(member -> RiskLevelOrder.max(member.currentRiskLevel(), member.potentialRiskLevel()))
                .reduce("LOW", RiskLevelOrder::max);
        return RiskLevelOrder.rank(maxRisk) >= RiskLevelOrder.rank(properties.getSingletonEventMinRiskLevel());
    }

    private Comparator<EventAggregationContent> representativeOrder() {
        return Comparator.comparingInt((EventAggregationContent value) -> RiskLevelOrder.rank(value.currentRiskLevel())).reversed()
                .thenComparing(Comparator.comparingInt((EventAggregationContent value) -> RiskLevelOrder.rank(value.potentialRiskLevel())).reversed())
                .thenComparing(Comparator.comparingLong(EventAggregationContent::engagement).reversed())
                .thenComparing(Comparator.comparingLong(EventAggregationContent::followerCount).reversed())
                .thenComparing(Comparator.comparingInt((EventAggregationContent value) -> value.comparableText().length()).reversed())
                .thenComparing(EventAggregationContent::publishedAt)
                .thenComparingLong(EventAggregationContent::contentId);
    }

    private String dominant(List<EventAggregationContent> members, java.util.function.Function<EventAggregationContent, String> value, String fallback) {
        Map<String, Long> counts = members.stream().map(value).filter(this::text)
                .collect(Collectors.groupingBy(item -> item, LinkedHashMap::new, Collectors.counting()));
        return counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).findFirst().orElse(fallback);
    }
    private boolean text(String value) { return value != null && !value.isBlank(); }
    private String limit(String value, int max) { if (value == null) return ""; return value.length() <= max ? value : value.substring(0, max); }

    private static final class MutableCluster {
        private final List<EventAggregationContent> members = new ArrayList<>();
        private final Map<Long, MatchExplanation> explanations = new HashMap<>();
        private MutableCluster(EventAggregationContent first) { members.add(first); explanations.put(first.contentId(), new MatchExplanation(1d, false, false, 1d, 0, false, List.of("SINGLETON_SEED"))); }
        private void add(EventAggregationContent content, MatchExplanation explanation) { members.add(content); explanations.put(content.contentId(), explanation); }
        private LocalDateTime firstSeen() { return members.getFirst().publishedAt(); }
        private long firstContentId() { return members.getFirst().contentId(); }
    }
    private record ClusterMatch(MutableCluster cluster, MatchExplanation explanation) { }
}
