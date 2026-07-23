package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum RiskLevel implements CodeDisplayEnum {
    LOW("LOW", "低"),
    MEDIUM("MEDIUM", "中"),
    HIGH("HIGH", "高"),
    CRITICAL("CRITICAL", "重大");

    private final String code;
    private final String displayName;

    RiskLevel(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
