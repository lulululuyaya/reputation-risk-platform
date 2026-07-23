package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum PublisherType implements CodeDisplayEnum {
    GENERAL_USER("GENERAL_USER", "普通用户"),
    COMPLAINT_USER("COMPLAINT_USER", "投诉用户"),
    VERIFIED_INDIVIDUAL("VERIFIED_INDIVIDUAL", "认证个人用户"),
    SELF_MEDIA_AUTHOR("SELF_MEDIA_AUTHOR", "自媒体作者"),
    KOL("KOL", "大V/KOL"),
    JOURNALIST("JOURNALIST", "记者"),
    MEDIA_ORGANIZATION("MEDIA_ORGANIZATION", "媒体机构"),
    BANK_OFFICIAL_ACCOUNT("BANK_OFFICIAL_ACCOUNT", "银行官方账号"),
    OTHER_ENTERPRISE_OFFICIAL_ACCOUNT("OTHER_ENTERPRISE_OFFICIAL_ACCOUNT", "其他企业官方账号"),
    GOVERNMENT_OR_REGULATOR("GOVERNMENT_OR_REGULATOR", "政府/监管机构"),
    INDUSTRY_EXPERT("INDUSTRY_EXPERT", "行业专家"),
    LEGAL_PROFESSIONAL("LEGAL_PROFESSIONAL", "律师/法律从业者"),
    CUSTOMER_SERVICE_ACCOUNT("CUSTOMER_SERVICE_ACCOUNT", "客服账号"),
    MARKETING_PROMOTION_ACCOUNT("MARKETING_PROMOTION_ACCOUNT", "营销推广账号");

    private final String code;
    private final String displayName;

    PublisherType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
