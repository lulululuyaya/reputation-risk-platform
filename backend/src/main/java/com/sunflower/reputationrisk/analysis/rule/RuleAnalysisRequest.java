package com.sunflower.reputationrisk.analysis.rule;

import java.time.LocalDateTime;
import java.util.List;

public record RuleAnalysisRequest(long contentId, String title, String contentText, String platformCode,
                                  String publisherType, LocalDateTime publishedAt, long latestEngagement,
                                  long previousEngagement, long latestCommentCount, long commentCount,
                                  String commentSummary, List<String> enabledCategories, List<String> enabledIssues) {
    public String text() { return ((title == null ? "" : title) + " " + (contentText == null ? "" : contentText)).trim(); }
}
