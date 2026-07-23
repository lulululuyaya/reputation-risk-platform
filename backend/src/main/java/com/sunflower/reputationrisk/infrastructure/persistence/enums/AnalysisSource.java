package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum AnalysisSource implements CodeDisplayEnum {
    RULE("RULE", "规则"),
    MODEL("MODEL", "模型"),
    MANUAL("MANUAL", "人工");

    private final String code;
    private final String displayName;

    AnalysisSource(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
