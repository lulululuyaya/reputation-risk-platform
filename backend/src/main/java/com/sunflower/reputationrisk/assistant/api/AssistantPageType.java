package com.sunflower.reputationrisk.assistant.api;

/**
 * Page contexts supported by the assistant. Non-event pages (DASHBOARD, EVENT_LIST, etc.)
 * return general responses without event-specific tools.
 */
public enum AssistantPageType {
    DASHBOARD,
    EVENT_LIST,
    EVENT_DETAIL,
    WORK_ORDER_LIST,
    WORK_ORDER_DETAIL,
    KNOWLEDGE_SEARCH,
    CASE_DETAIL,
    SOP_DETAIL,
    OTHER
}
