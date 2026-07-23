package com.sunflower.reputationrisk.assistant.api;

/** Stable warning codes distinguish source limitations from business conclusions. */
public enum AssistantWarningCode {
    TEMPLATE_FALLBACK,
    MODEL_NOT_ENABLED,
    MODEL_STUB_NOT_AVAILABLE,
    RISK_NOT_AVAILABLE,
    TIMELINE_NOT_AVAILABLE,
    NO_MANUAL_REVIEW,
    REVIEW_NOT_AVAILABLE,
    NO_ROUTING,
    ROUTING_NOT_AVAILABLE,
    NO_WORK_ORDERS,
    WORK_ORDERS_NOT_AVAILABLE,
    ISSUE_CODE_MISSING,
    RISK_FALLBACK_INCLUDED,
    RISK_FEATURES_INSUFFICIENT,
    PARTIAL_DATA_NOT_VISIBLE,
    KNOWLEDGE_NOT_ENABLED,
    NO_PUBLISHED_KNOWLEDGE,
    DRAFT_ONLY
}
