package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum PlatformNature implements CodeDisplayEnum {
    SOCIAL_MEDIA("SOCIAL_MEDIA", "社交媒体"),
    LIFESTYLE_CONTENT_COMMUNITY("LIFESTYLE_CONTENT_COMMUNITY", "生活方式内容社区"),
    KNOWLEDGE_QA_COMMUNITY("KNOWLEDGE_QA_COMMUNITY", "问答知识社区"),
    SHORT_VIDEO_PLATFORM("SHORT_VIDEO_PLATFORM", "短视频平台"),
    FORUM_COMMUNITY("FORUM_COMMUNITY", "论坛社区"),
    THIRD_PARTY_COMPLAINT_PLATFORM("THIRD_PARTY_COMPLAINT_PLATFORM", "第三方投诉平台"),
    GOVERNMENT_COMPLAINT_PLATFORM("GOVERNMENT_COMPLAINT_PLATFORM", "政务投诉受理平台"),
    COMPREHENSIVE_NEWS_MEDIA("COMPREHENSIVE_NEWS_MEDIA", "综合新闻媒体"),
    FINANCIAL_VERTICAL_MEDIA("FINANCIAL_VERTICAL_MEDIA", "财经垂直媒体");

    private final String code;
    private final String displayName;

    PlatformNature(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
