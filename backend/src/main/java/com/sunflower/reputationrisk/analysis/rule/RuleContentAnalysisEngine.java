package com.sunflower.reputationrisk.analysis.rule;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RuleContentAnalysisEngine {
    private final RelevanceRule relevance = new RelevanceRule(); private final ContentTypeRule contentType = new ContentTypeRule();
    private final SentimentRule sentiment = new SentimentRule(); private final BusinessCategoryRule category = new BusinessCategoryRule();
    private final IssueCandidateRule issue = new IssueCandidateRule(); private final SemanticRiskRule semantic = new SemanticRiskRule();
    private final RiskScoreCalculator scoring = new RiskScoreCalculator();
    public RuleAnalysisResult analyze(RuleAnalysisRequest request, List<RiskLevelConfig> levels, List<RiskTriggerRule> triggers) {
        List<RuleEvidence> evidence = new ArrayList<>(); String text = request.text(); boolean relevant = relevance.apply(text, evidence);
        String type = contentType.apply(text, evidence); String sentimentCode = sentiment.apply(text, evidence);
        String categoryCode = category.apply(text, request.enabledCategories(), evidence); String issueCode = relevant ? issue.apply(text, request.enabledIssues(), evidence) : null;
        Map<String, Boolean> signals = semantic.apply(text, request.latestEngagement(), request.previousEngagement(), evidence);
        RiskScoreCalculator.Scores scores = scoring.calculate(sentimentCode, type, signals, request.latestEngagement(), request.previousEngagement(), levels, triggers);
        boolean review = !relevant || issueCode == null || scores.manualReviewRequired()
                || "HIGH".equals(scores.currentLevel()) || "CRITICAL".equals(scores.currentLevel());
        BigDecimal confidence = BigDecimal.valueOf(Math.min(0.95, 0.45 + evidence.size() * 0.05));
        evidence.add(new RuleEvidence("review", "result", String.valueOf(review), review ? "未确认 issue 或高风险" : "规则充分命中"));
        return new RuleAnalysisResult(relevant, type, sentimentCode, categoryCode, issueCode, signals, scores.current(), scores.potential(), scores.currentLevel(), scores.potentialLevel(), review, confidence, evidence);
    }
}
