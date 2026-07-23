package com.sunflower.reputationrisk.analysis.integration;

import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.BusinessCategory;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.IssueDefinition;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.BusinessCategoryMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDefinitionMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Resolves Agent candidates against the enabled BIZ-1 dictionaries without creating master data. */
public class AgentBusinessDictionaryValidator {
    private final BusinessCategoryMapper businessCategories;
    private final IssueDefinitionMapper issues;

    public AgentBusinessDictionaryValidator(BusinessCategoryMapper businessCategories, IssueDefinitionMapper issues) {
        this.businessCategories = Objects.requireNonNull(businessCategories, "businessCategories");
        this.issues = Objects.requireNonNull(issues, "issues");
    }

    public DictionaryValidationResult validate(AnalysisAgentResult result) {
        Objects.requireNonNull(result, "result");
        String acceptedCategory = null;
        String rejectedCategory = null;
        if (result.businessCategoryCandidate() != null && !result.businessCategoryCandidate().isBlank()) {
            String candidate = result.businessCategoryCandidate().trim();
            BusinessCategory category = businessCategories.findByCategoryCode(candidate);
            if (category != null && Boolean.TRUE.equals(category.getEnabled())) {
                acceptedCategory = candidate;
            } else {
                rejectedCategory = candidate;
            }
        }

        List<String> acceptedIssues = new ArrayList<>();
        List<RejectedCandidate> rejectedIssues = new ArrayList<>();
        for (String candidate : result.issueCodeCandidates()) {
            String normalized = candidate.trim();
            IssueDefinition issue = issues.findAnyByIssueCode(normalized);
            if (issue == null) {
                rejectedIssues.add(new RejectedCandidate(normalized, "UNKNOWN_ISSUE_CODE"));
            } else if (!Boolean.TRUE.equals(issue.getEnabled())) {
                rejectedIssues.add(new RejectedCandidate(normalized, "DISABLED_ISSUE_CODE"));
            } else {
                acceptedIssues.add(normalized);
            }
        }
        return new DictionaryValidationResult(acceptedCategory, rejectedCategory, List.copyOf(acceptedIssues), List.copyOf(rejectedIssues));
    }

    public record DictionaryValidationResult(
            String acceptedBusinessCategoryCandidate,
            String rejectedBusinessCategoryCandidate,
            List<String> acceptedIssueCodeCandidates,
            List<RejectedCandidate> rejectedCandidates
    ) {
        public boolean hasRejectedCandidates() {
            return rejectedBusinessCategoryCandidate != null || !rejectedCandidates.isEmpty();
        }
    }

    public record RejectedCandidate(String issueCode, String reason) {
    }
}
