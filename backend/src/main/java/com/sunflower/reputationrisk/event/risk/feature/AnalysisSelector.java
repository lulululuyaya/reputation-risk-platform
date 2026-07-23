package com.sunflower.reputationrisk.event.risk.feature;

import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.ContentAnalysisCandidate;
import static com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.AnalysisSource;
import java.time.LocalDateTime;
import java.util.*;

/** Selects the newest valid LLM audit, with rule analysis as an explicit fallback only. */
public final class AnalysisSelector {
    public Map<Long, SelectedAnalysis> select(Collection<Long> memberIds, List<ContentAnalysisCandidate> candidates, LocalDateTime assessmentTime) {
        Map<Long, List<ContentAnalysisCandidate>> grouped = new HashMap<>();
        Set<Long> ids = Set.copyOf(memberIds);
        for (ContentAnalysisCandidate candidate : candidates) {
            if (ids.contains(candidate.contentId()) && "SUCCESS".equals(candidate.analysisStatus()) && !candidate.analyzedAt().isAfter(assessmentTime))
                grouped.computeIfAbsent(candidate.contentId(), ignored -> new ArrayList<>()).add(candidate);
        }
        Map<Long, SelectedAnalysis> selected = new TreeMap<>();
        for (Long contentId : ids) {
            List<ContentAnalysisCandidate> values = grouped.getOrDefault(contentId, List.of());
            ContentAnalysisCandidate llm = newest(values, "llm-analysis-v1");
            ContentAnalysisCandidate rule = llm == null ? newest(values, "rule-analysis-v1") : null;
            if (llm != null) selected.put(contentId, new SelectedAnalysis(llm, AnalysisSource.LLM_SUCCESS));
            else if (rule != null) selected.put(contentId, new SelectedAnalysis(rule, AnalysisSource.RULE_FALLBACK));
        }
        return Map.copyOf(selected);
    }
    private ContentAnalysisCandidate newest(List<ContentAnalysisCandidate> values, String key) {
        return values.stream().filter(value -> key.equals(value.analysisKey()))
                .max(Comparator.comparing(ContentAnalysisCandidate::analyzedAt).thenComparingLong(ContentAnalysisCandidate::analysisId)).orElse(null);
    }
    public record SelectedAnalysis(ContentAnalysisCandidate value, AnalysisSource source) { }
}
