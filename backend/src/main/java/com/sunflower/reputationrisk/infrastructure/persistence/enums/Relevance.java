package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum Relevance implements CodeDisplayEnum {
    RELEVANT("RELEVANT", "相关"),
    IRRELEVANT("IRRELEVANT", "不相关"),
    UNCERTAIN("UNCERTAIN", "待确认");

    private final String code;
    private final String displayName;

    Relevance(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
