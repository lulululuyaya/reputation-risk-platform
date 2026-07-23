package com.sunflower.reputationrisk.assistant.api;

/** Suggestions are navigation or draft-preparation hints, never a mutation command. */
public enum AssistantSuggestedActionCode {
    OPEN_EVENT_DETAIL,
    OPEN_EVENT_REVIEW,
    OPEN_ROUTING_DETAIL,
    OPEN_WORK_ORDER_DETAIL,
    OPEN_WORK_ORDER_CREATE,
    REFRESH_ASSISTANT_CONTEXT,
    VIEW_EVENT_DETAIL,
    VIEW_LATEST_RISK,
    VIEW_LATEST_REVIEW,
    VIEW_LATEST_ROUTING,
    VIEW_EVENT_WORK_ORDERS,
    SEARCH_PUBLISHED_KNOWLEDGE,
    PREPARE_CASE_CANDIDATE_DRAFT,
    PREPARE_SOP_CANDIDATE_DRAFT
}
