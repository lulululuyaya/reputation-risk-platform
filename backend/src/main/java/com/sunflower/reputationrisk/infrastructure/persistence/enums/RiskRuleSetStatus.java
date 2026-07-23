package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum RiskRuleSetStatus implements CodeDisplayEnum {
    DRAFT("DRAFT", "草稿"),
    PUBLISHED("PUBLISHED", "已发布"),
    EXPIRED("EXPIRED", "已失效");

    private final String code;
    private final String displayName;

    RiskRuleSetStatus(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
