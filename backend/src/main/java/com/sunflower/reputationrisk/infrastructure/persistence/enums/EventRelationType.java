package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum EventRelationType implements CodeDisplayEnum {
    PRIMARY_CONTENT("PRIMARY_CONTENT", "主事件内容"),
    DERIVED_DISCUSSION("DERIVED_DISCUSSION", "衍生讨论"),
    REPOST_PROPAGATION("REPOST_PROPAGATION", "转发传播"),
    MEDIA_FOLLOW_UP("MEDIA_FOLLOW_UP", "媒体跟进"),
    OFFICIAL_RESPONSE("OFFICIAL_RESPONSE", "官方回应"),
    FOLLOW_UP_DISPOSAL("FOLLOW_UP_DISPOSAL", "后续处置"),
    RECURRENCE("RECURRENCE", "复发内容");

    private final String code;
    private final String displayName;

    EventRelationType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
