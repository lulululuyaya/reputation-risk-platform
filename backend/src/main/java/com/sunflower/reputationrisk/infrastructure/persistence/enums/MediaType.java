package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum MediaType implements CodeDisplayEnum {
    TEXT("TEXT", "纯文本"),
    IMAGE("IMAGE", "图片"),
    VIDEO("VIDEO", "视频"),
    AUDIO("AUDIO", "音频"),
    MIXED("MIXED", "图文或多媒体混合");

    private final String code;
    private final String displayName;

    MediaType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
