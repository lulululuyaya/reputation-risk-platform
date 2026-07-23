package com.sunflower.reputationrisk.analysis.rule;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuleContentAnalysisEngineTest {
    private final RuleContentAnalysisEngine engine = new RuleContentAnalysisEngine();
    private final List<RiskLevelConfig> levels = List.of(level("LOW", 0, 39), level("MEDIUM", 40, 59), level("HIGH", 60, 79), level("CRITICAL", 80, 100));

    @Test void recognizesIrrelevantAndKeepsEvidence() { RuleAnalysisResult result = analyze("太阳花银行信用卡旅游攻略和美食探店", 1, 1); assertThat(result.relevant()).isFalse(); assertThat(result.evidence()).isNotEmpty(); }
    @Test void recognizesComplaintAndRepaymentPolicyOnlyFromEnabledIssues() { RuleAnalysisResult result = analyze("太阳花信用卡最低还款账单规则不合理，我要投诉", 10, 2); assertThat(result.contentType()).isEqualTo("COMPLAINT_RECORD"); assertThat(result.businessCategoryCode()).isEqualTo("REPAYMENT_METHOD"); assertThat(result.issueCode()).isEqualTo("REPAYMENT_POLICY_DISPUTE"); }
    @Test void recognizesOfficialResponseAndNegation() { RuleAnalysisResult result = analyze("太阳花银行官方回应：问题已经解决，并不失望", 2, 1); assertThat(result.contentType()).isEqualTo("OFFICIAL_RESPONSE"); assertThat(result.sentiment()).isNotEqualTo("NEGATIVE"); }
    @Test void boundsScoresAndRaisesPotentialForGrowthAndOutbreak() { RuleAnalysisResult result = analyze("太阳花信用卡二次发酵，媒体报道投诉和监管风险", 100, 10); assertThat(result.potentialRiskScore()).isGreaterThan(result.currentRiskScore()); assertThat(result.currentRiskScore()).isBetween(BigDecimal.ZERO, new BigDecimal("100")); assertThat(result.evidence()).isNotEmpty(); }
    private RuleAnalysisResult analyze(String text,long latest,long previous){return engine.analyze(new RuleAnalysisRequest(1,"",text,"WEIBO","GENERAL_USER", LocalDateTime.now(),latest,previous,0,0,"",List.of("REPAYMENT_METHOD","INTEREST_FEE"),List.of("REPAYMENT_POLICY_DISPUTE","REPAYMENT_CHANNEL_FAILURE")),levels,List.<RiskTriggerRule>of());}
    private RiskLevelConfig level(String code,int min,int max){RiskLevelConfig value=new RiskLevelConfig();value.setRiskLevel(code);value.setMinScore(BigDecimal.valueOf(min));value.setMaxScore(BigDecimal.valueOf(max));return value;}
}
