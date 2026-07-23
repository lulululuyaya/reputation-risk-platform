package com.sunflower.reputationrisk.analysis.rule;

import java.util.List;
public final class IssueCandidateRule {
    public String apply(String text, List<String> enabledIssues, List<RuleEvidence> evidence) {
        if (enabledIssues.contains("REPAYMENT_CHANNEL_FAILURE") && (text.contains("还款失败") || text.contains("还不上") || text.contains("入口") || text.contains("系统故障"))) return hit("REPAYMENT_CHANNEL_FAILURE", evidence);
        if (enabledIssues.contains("REPAYMENT_POLICY_DISPUTE") && (text.contains("还款规则") || text.contains("最低还款") || text.contains("扣款") || text.contains("账单"))) return hit("REPAYMENT_POLICY_DISPUTE", evidence);
        return null;
    }
    private String hit(String code, List<RuleEvidence> evidence) { evidence.add(new RuleEvidence("issue-candidate", "text", code, "仅从启用 issueDefinition 选择")); return code; }
}
