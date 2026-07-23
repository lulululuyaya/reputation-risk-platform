package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum EventStatus implements CodeDisplayEnum {
    NEW("NEW", "新建"),
    ANALYZED("ANALYZED", "已研判"),
    REVIEW("REVIEW", "待人工复核"),
    ROUTED("ROUTED", "已路由"),
    PROCESSING("PROCESSING", "处理中"),
    OBSERVING("OBSERVING", "观察中"),
    CLOSED("CLOSED", "已关闭"),
    REOPENED("REOPENED", "重新开启");

    private final String code;
    private final String displayName;

    EventStatus(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
