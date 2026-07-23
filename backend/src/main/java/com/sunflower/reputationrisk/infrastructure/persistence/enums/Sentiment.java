package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum Sentiment implements CodeDisplayEnum {
    POSITIVE("POSITIVE", "正面"),
    NEUTRAL("NEUTRAL", "中性"),
    NEGATIVE("NEGATIVE", "负面"),
    CONTROVERSIAL("CONTROVERSIAL", "争议性");

    private final String code;
    private final String displayName;

    Sentiment(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
