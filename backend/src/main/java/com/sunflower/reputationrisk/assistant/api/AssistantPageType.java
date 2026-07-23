package com.sunflower.reputationrisk.assistant.api;

/**
 * Page contexts supported by the frozen MVP contract. New contexts require a
 * contract version rather than silently falling back to an event lookup.
 */
public enum AssistantPageType {
    EVENT_DETAIL,
    WORK_ORDER_DETAIL
}
