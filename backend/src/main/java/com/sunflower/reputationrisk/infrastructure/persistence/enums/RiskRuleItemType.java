package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum RiskRuleItemType implements CodeDisplayEnum {
    RISK_LEVEL_BOUNDARY("RISK_LEVEL_BOUNDARY", "风险等级边界"),
    OBSERVATION_WINDOW("OBSERVATION_WINDOW", "观察时长"),
    MANUAL_REVIEW_CONDITION("MANUAL_REVIEW_CONDITION", "人工复核条件"),
    ESCALATION_CONDITION("ESCALATION_CONDITION", "升级条件");

    private final String code;
    private final String displayName;

    RiskRuleItemType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
