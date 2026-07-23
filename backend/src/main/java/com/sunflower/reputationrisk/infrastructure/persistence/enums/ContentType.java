package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum ContentType implements CodeDisplayEnum {
    USER_POST("USER_POST", "用户发帖"),
    NEWS_REPORT("NEWS_REPORT", "新闻报道"),
    COMPLAINT_RECORD("COMPLAINT_RECORD", "投诉受理记录"),
    QUESTION_ANSWER("QUESTION_ANSWER", "问答内容"),
    GENERAL_DISCUSSION("GENERAL_DISCUSSION", "普通讨论"),
    USAGE_EXPERIENCE("USAGE_EXPERIENCE", "使用体验"),
    PRODUCT_RECOMMENDATION("PRODUCT_RECOMMENDATION", "产品推荐"),
    USER_INQUIRY("USER_INQUIRY", "用户咨询"),
    USER_HELP_REQUEST("USER_HELP_REQUEST", "用户求助"),
    USER_COMPLAINT("USER_COMPLAINT", "用户投诉"),
    CONTROVERSY_DISCUSSION("CONTROVERSY_DISCUSSION", "争议讨论"),
    MEDIA_REPORT("MEDIA_REPORT", "媒体报道"),
    IN_DEPTH_REPORT("IN_DEPTH_REPORT", "深度报道"),
    OFFICIAL_RESPONSE("OFFICIAL_RESPONSE", "官方回应"),
    OFFICIAL_ANNOUNCEMENT("OFFICIAL_ANNOUNCEMENT", "公告声明"),
    EXPERT_INTERPRETATION("EXPERT_INTERPRETATION", "专家解读"),
    LEGAL_ANALYSIS("LEGAL_ANALYSIS", "律师分析"),
    REGULATORY_INFORMATION("REGULATORY_INFORMATION", "监管信息"),
    MARKETING_PROMOTION("MARKETING_PROMOTION", "营销推广内容");

    private final String code;
    private final String displayName;

    ContentType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
