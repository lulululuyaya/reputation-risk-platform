package com.sunflower.reputationrisk.analysis.integration;

import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.analysis.agent.SemanticRiskSignals;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.BusinessCategory;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.IssueDefinition;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.BusinessCategoryMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDefinitionMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentBusinessDictionaryValidatorTest {
    private final BusinessCategoryMapper categories = mock(BusinessCategoryMapper.class);
    private final IssueDefinitionMapper issues = mock(IssueDefinitionMapper.class);
    private final AgentBusinessDictionaryValidator validator = new AgentBusinessDictionaryValidator(categories, issues);

    @Test
    void acceptsOnlyEnabledBusinessAndIssueCandidatesAndRecordsTheRest() {
        when(categories.findByCategoryCode("INTEREST_FEE")).thenReturn(category(true));
        when(issues.findAnyByIssueCode("ISSUE_ENABLED")).thenReturn(issue(true));
        when(issues.findAnyByIssueCode("ISSUE_DISABLED")).thenReturn(issue(false));
        when(issues.findAnyByIssueCode("ISSUE_UNKNOWN")).thenReturn(null);

        AgentBusinessDictionaryValidator.DictionaryValidationResult result = validator.validate(result(
                "INTEREST_FEE", List.of("ISSUE_ENABLED", "ISSUE_DISABLED", "ISSUE_UNKNOWN")));

        assertThat(result.acceptedBusinessCategoryCandidate()).isEqualTo("INTEREST_FEE");
        assertThat(result.acceptedIssueCodeCandidates()).containsExactly("ISSUE_ENABLED");
        assertThat(result.rejectedCandidates()).extracting(AgentBusinessDictionaryValidator.RejectedCandidate::issueCode)
                .containsExactly("ISSUE_DISABLED", "ISSUE_UNKNOWN");
        assertThat(result.rejectedCandidates()).extracting(AgentBusinessDictionaryValidator.RejectedCandidate::reason)
                .containsExactly("DISABLED_ISSUE_CODE", "UNKNOWN_ISSUE_CODE");
    }

    @Test
    void disabledBusinessCandidateIsNotSilentlyAccepted() {
        when(categories.findByCategoryCode("INTEREST_FEE")).thenReturn(category(false));

        AgentBusinessDictionaryValidator.DictionaryValidationResult result = validator.validate(result("INTEREST_FEE", List.of()));

        assertThat(result.acceptedBusinessCategoryCandidate()).isNull();
        assertThat(result.rejectedBusinessCategoryCandidate()).isEqualTo("INTEREST_FEE");
        assertThat(result.hasRejectedCandidates()).isTrue();
    }

    private AnalysisAgentResult result(String category, List<String> issueCandidates) {
        return new AnalysisAgentResult(true, "USER_POST", "NEGATIVE", "诉求", category, issueCandidates,
                new SemanticRiskSignals(false, false, false, false, false, false, false, false, 0.8),
                false, false, false, true, 0.8, List.of(), "fixture-agent", "fixture-v1",
                "content-analysis-agent-v1", "llm-analysis-v1", null, null, 1, 0L);
    }

    private BusinessCategory category(boolean enabled) {
        BusinessCategory category = new BusinessCategory();
        category.setEnabled(enabled);
        return category;
    }

    private IssueDefinition issue(boolean enabled) {
        IssueDefinition issue = new IssueDefinition();
        issue.setEnabled(enabled);
        return issue;
    }
}
