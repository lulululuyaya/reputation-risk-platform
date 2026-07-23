package com.sunflower.reputationrisk.event.aggregation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/** Conservative deterministic clusterer: a category alone can never create a match. */
class RuleEventAggregator {
    private final EventAggregationProperties properties;
    private final ChineseTextSimilarity similarity = new ChineseTextSimilarity();
    private final EntityOverlap entities = new EntityOverlap();
    private final EventFingerprintGenerator fingerprints = new EventFingerprintGenerator();
    private final EventSemanticEmbeddingService embeddings;
    private final EventGreyZoneReviewService greyZoneReviews;

    RuleEventAggregator(EventAggregationProperties properties) { this(properties, EventSemanticEmbeddingService.DISABLED, EventGreyZoneReviewService.DISABLED); }
    RuleEventAggregator(EventAggregationProperties properties, EventSemanticEmbeddingService embeddings, EventGreyZoneReviewService greyZoneReviews) {
        this.properties = Objects.requireNonNull(properties);
        this.embeddings = embeddings == null ? EventSemanticEmbeddingService.DISABLED : embeddings;
        this.greyZoneReviews = greyZoneReviews == null ? EventGreyZoneReviewService.DISABLED : greyZoneReviews;
    }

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
                .limit(properties.isHybridEnabled() ? properties.getCandidateTopK() : Long.MAX_VALUE)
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
        if (properties.isHybridEnabled()) return compareHybrid(candidate, member);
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
        return explanation(score, sameIssue, sameBusiness, textScore, hours, sameUrl, List.copyOf(reasons),
                "AUTO_MERGE", "MERGED", similarity.score(candidate.coreAppeal(), member.coreAppeal()), null,
                entities.score(candidate, member), timeDistanceScore(hours), confidenceScore(candidate, member), false,
                null, null, false, null, null, null, null, null, null, member.contentId());
    }

    private MatchExplanation compareHybrid(EventAggregationContent candidate, EventAggregationContent member) {
        boolean sameUrl = text(candidate.sourceUrl()) && candidate.sourceUrl().equals(member.sourceUrl());
        boolean sameIssue = text(candidate.issueCode()) && candidate.issueCode().equals(member.issueCode());
        boolean sameBusiness = text(candidate.businessCategory()) && candidate.businessCategory().equals(member.businessCategory());
        double textScore = similarity.score(candidate.comparableText(), member.comparableText());
        double appealScore = similarity.score(candidate.coreAppeal(), member.coreAppeal());
        double entityScore = entities.score(candidate, member);
        long hours = Math.abs(Duration.between(candidate.publishedAt(), member.publishedAt()).toHours());
        double timeScore = timeDistanceScore(hours);
        double confidence = confidenceScore(candidate, member);
        boolean withinWindow = hours <= properties.getTimeWindowHours();
        List<String> reasons = new ArrayList<>();
        if (sameUrl) reasons.add("SAME_SOURCE_URL");
        if (sameIssue) reasons.add("ISSUE_CODE_MATCH");
        if (sameBusiness) reasons.add("BUSINESS_CATEGORY_MATCH");
        if (textScore >= properties.getTextSimilarityThreshold()) reasons.add("TEXT_SIMILARITY_ABOVE_THRESHOLD");
        if (withinWindow) reasons.add("WITHIN_TIME_WINDOW");
        if (entityScore > 0d) reasons.add("ENTITY_OVERLAP");

        Double embeddingScore = null;
        String embeddingModel = null;
        String degradation = null;
        boolean embeddingUsed = false;
        if (properties.isEmbeddingEnabled()) {
            OptionalDouble value = embeddings.similarity(candidate, member);
            if (value.isPresent()) {
                embeddingScore = value.getAsDouble();
                embeddingModel = embeddings.modelName();
                embeddingUsed = true;
                if (embeddingScore >= properties.getTextSimilarityThreshold()) reasons.add("EMBEDDING_SIMILARITY_ABOVE_THRESHOLD");
            } else {
                degradation = embeddings.degradationReason();
                reasons.add("EMBEDDING_DEGRADED_RULE_ONLY");
            }
        }

        double score = weightedScore(sameUrl, sameIssue, sameBusiness, appealScore, textScore, embeddingScore, timeScore, entityScore, false, confidence);
        if (sameUrl) score = Math.max(score, 0.96d);
        if (sameIssue && sameBusiness && withinWindow && textScore >= properties.getTextSimilarityThreshold()) score = Math.max(score, 0.82d);
        if (textScore >= properties.getHighTextSimilarityThreshold()) score = Math.max(score, 0.80d);
        if (embeddingScore != null && embeddingScore >= properties.getHighTextSimilarityThreshold() && (sameBusiness || sameIssue)) score = Math.max(score, 0.80d);
        boolean recallable = !reasons.isEmpty() || score > properties.getAutoSeparateThreshold();
        if (properties.isRequireBusinessMatch() && !sameBusiness && !sameUrl && textScore < properties.getHighTextSimilarityThreshold()
                && (embeddingScore == null || embeddingScore < properties.getHighTextSimilarityThreshold())) recallable = false;
        if (!withinWindow && !sameUrl && textScore < properties.getHighTextSimilarityThreshold()
                && (embeddingScore == null || embeddingScore < properties.getHighTextSimilarityThreshold())) recallable = false;
        if (!recallable) return null;

        String stage;
        String code;
        boolean llmUsed = false;
        Boolean llmSame = null;
        Double llmConfidence = null;
        String llmModel = null, llmVersion = null, llmPrompt = null;
        Long llmDuration = null;
        if (score >= properties.getAutoMergeThreshold()) {
            stage = "AUTO_MERGE"; code = "MERGED";
        } else if (score <= properties.getAutoSeparateThreshold()) {
            return null;
        } else {
            MatchExplanation pre = explanation(score, sameIssue, sameBusiness, textScore, hours, sameUrl, List.copyOf(reasons),
                    "GRAY_ZONE", "MANUAL_REVIEW", appealScore, embeddingScore, entityScore, timeScore, confidence, embeddingUsed,
                    embeddingModel, degradation, false, null, null, null, null, null, null, member.contentId());
            var review = greyZoneReviews.review(candidate, member, pre);
            if (review.isPresent()) {
                LlmGreyZoneReview llm = review.get();
                llmUsed = true; llmSame = llm.sameEvent(); llmConfidence = llm.confidence(); llmModel = llm.modelName();
                llmVersion = llm.modelVersion(); llmPrompt = llm.promptVersion(); llmDuration = llm.durationMs();
                if (llm.degradationReason() != null) degradation = llm.degradationReason();
                reasons.addAll(llm.reasons().stream().map(reason -> "LLM_REASON:" + reason).toList());
                if (llm.sameEvent() && llm.confidence() >= properties.getLlmMinConfidence() && !llm.manualReviewRequired()) {
                    stage = "LLM_CONFIRMED"; code = "MERGED";
                } else {
                    return null;
                }
            } else {
                stage = "GRAY_ZONE"; code = "MANUAL_REVIEW";
                return null;
            }
        }
        return explanation(score, sameIssue, sameBusiness, textScore, hours, sameUrl, List.copyOf(reasons), stage, code,
                appealScore, embeddingScore, entityScore, timeScore, confidence, embeddingUsed, embeddingModel, degradation,
                llmUsed, llmSame, llmConfidence, llmModel, llmVersion, llmPrompt, llmDuration, member.contentId());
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

    private final class MutableCluster {
        private final List<EventAggregationContent> members = new ArrayList<>();
        private final Map<Long, MatchExplanation> explanations = new HashMap<>();
        private MutableCluster(EventAggregationContent first) {
            members.add(first);
            explanations.put(first.contentId(), explanation(1d, false, false, 1d, 0, false, List.of("SINGLETON_SEED"),
                    "AUTO_MERGE", "MERGED", 1d, null, 0d, 1d, Math.max(0d, Math.min(1d, first.confidence())),
                    false, null, null, false, null, null, null, null, null, null, null));
        }
        private void add(EventAggregationContent content, MatchExplanation explanation) { members.add(content); explanations.put(content.contentId(), explanation); }
        private LocalDateTime firstSeen() { return members.getFirst().publishedAt(); }
        private long firstContentId() { return members.getFirst().contentId(); }
    }
    private record ClusterMatch(MutableCluster cluster, MatchExplanation explanation) { }

    private MatchExplanation explanation(double score, boolean sameIssue, boolean sameBusiness, double textScore, long hours,
                                         boolean sameUrl, List<String> reasons, String stage, String code,
                                         double appealScore, Double embeddingScore, double entityScore, double timeScore,
                                         double confidence, boolean embeddingUsed, String embeddingModel, String degradation,
                                         boolean llmUsed, Boolean llmSame, Double llmConfidence, String llmModel,
                                         String llmVersion, String llmPrompt, Long llmDuration, Long matchedContentId) {
        Map<String, Object> features = new LinkedHashMap<>();
        features.put("sourceUrlMatched", sameUrl);
        features.put("issueCodeMatched", sameIssue);
        features.put("businessCategoryMatched", sameBusiness);
        features.put("coreAppealSimilarity", appealScore);
        features.put("textSimilarity", textScore);
        features.put("embeddingSimilarity", embeddingScore);
        features.put("timeDifferenceHours", hours);
        features.put("timeDistanceScore", timeScore);
        features.put("entityOverlapScore", entityScore);
        features.put("analysisConfidenceScore", confidence);
        features.put("weights", Map.of(
                "sourceUrl", properties.getWeights().getSourceUrl(),
                "issueCode", properties.getWeights().getIssueCode(),
                "businessCategory", properties.getWeights().getBusinessCategory(),
                "coreAppeal", properties.getWeights().getCoreAppeal(),
                "textSimilarity", properties.getWeights().getTextSimilarity(),
                "embedding", properties.getWeights().getEmbedding(),
                "timeDistance", properties.getWeights().getTimeDistance(),
                "entityOverlap", properties.getWeights().getEntityOverlap(),
                "propagation", properties.getWeights().getPropagation(),
                "analysisConfidence", properties.getWeights().getAnalysisConfidence()));
        features.put("aggregationRuleVersion", properties.getAggregationKey());
        return new MatchExplanation(round(score), sameIssue, sameBusiness, round(textScore), hours, sameUrl, reasons,
                stage, code, round(appealScore), embeddingScore == null ? null : round(embeddingScore), round(entityScore),
                round(timeScore), round(confidence), embeddingUsed, embeddingModel, degradation, llmUsed, llmSame,
                llmConfidence == null ? null : round(llmConfidence), llmModel, llmVersion, llmPrompt, llmDuration,
                matchedContentId, Collections.unmodifiableMap(new LinkedHashMap<>(features)));
    }

    private double weightedScore(boolean sameUrl, boolean sameIssue, boolean sameBusiness, double appealScore, double textScore,
                                 Double embeddingScore, double timeScore, double entityScore, boolean propagation, double confidence) {
        EventAggregationProperties.Weights w = properties.getWeights();
        double numerator = (sameUrl ? w.getSourceUrl() : 0d) + (sameIssue ? w.getIssueCode() : 0d)
                + (sameBusiness ? w.getBusinessCategory() : 0d) + (appealScore * w.getCoreAppeal())
                + (textScore * w.getTextSimilarity()) + ((embeddingScore == null ? 0d : embeddingScore) * w.getEmbedding())
                + (timeScore * w.getTimeDistance()) + (entityScore * w.getEntityOverlap())
                + (propagation ? w.getPropagation() : 0d) + (confidence * w.getAnalysisConfidence());
        double denominator = w.getSourceUrl() + w.getIssueCode() + w.getBusinessCategory() + w.getCoreAppeal()
                + w.getTextSimilarity() + w.getEmbedding() + w.getTimeDistance() + w.getEntityOverlap()
                + w.getPropagation() + w.getAnalysisConfidence();
        return denominator <= 0d ? 0d : numerator / denominator;
    }

    private double timeDistanceScore(long hours) {
        if (hours > properties.getTimeWindowHours()) return 0d;
        return 1d - ((double) hours / Math.max(1d, properties.getTimeWindowHours()));
    }

    private double confidenceScore(EventAggregationContent candidate, EventAggregationContent member) {
        return Math.max(0d, Math.min(1d, (candidate.confidence() + member.confidence()) / 2d));
    }

    private double round(double value) { return Math.round(value * 1_000_000d) / 1_000_000d; }
}
