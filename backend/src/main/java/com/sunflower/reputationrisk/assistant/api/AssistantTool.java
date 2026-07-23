package com.sunflower.reputationrisk.assistant.api;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** Controlled, auditable tool identifiers. They are not executable client commands. */
public enum AssistantTool {
    GET_EVENT_CONTEXT("get_event_context"),
    GET_EVENT_TIMELINE("get_event_timeline"),
    GET_LATEST_RISK("get_latest_risk"),
    GET_LATEST_REVIEW("get_latest_review"),
    GET_LATEST_ROUTING("get_latest_routing"),
    GET_EVENT_WORK_ORDERS("get_event_work_orders"),
    SEARCH_PUBLISHED_KNOWLEDGE("search_published_knowledge"),
    GENERATE_CASE_CANDIDATE_DRAFT("generate_case_candidate_draft"),
    GENERATE_SOP_CANDIDATE_DRAFT("generate_sop_candidate_draft");

    private final String code;

    AssistantTool(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }

    @JsonCreator
    public static AssistantTool fromCode(String code) {
        return Arrays.stream(values()).filter(value -> value.code.equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported assistant tool: " + code));
    }
}
