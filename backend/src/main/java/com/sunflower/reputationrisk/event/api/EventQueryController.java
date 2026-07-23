package com.sunflower.reputationrisk.event.api;

import com.sunflower.reputationrisk.event.query.EventQueryService;
import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;

import java.time.OffsetDateTime;

/** M3-B2 formal read-only boundary for the frozen rule-event-cluster-v1 materialization. */
@RestController
@Validated
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1/events")
public class EventQueryController {
    private final EventQueryService service;

    public EventQueryController(EventQueryService service) { this.service = service; }

    @GetMapping
    public ApiSuccessResponse<EventPageResponse> list(
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String currentRiskLevel,
            @RequestParam(required = false) String potentialRiskLevel,
            @RequestParam(required = false) String businessCategoryCode,
            @RequestParam(required = false) String platformCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime publishedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime publishedTo,
            @RequestParam(defaultValue = "NEGATIVE") String sentimentScope,
            @RequestParam(defaultValue = "lastPublishedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection, HttpServletRequest request) {
        EventQueryRequest query = new EventQueryRequest(pageNo, pageSize, keyword, status, currentRiskLevel,
                potentialRiskLevel, businessCategoryCode, platformCode, publishedFrom, publishedTo, sentimentScope, sortBy, sortDirection);
        LocalUser user = LocalAuthContext.current(request);
        return ApiSuccessResponse.ok(isMockLocal(user) ? service.list(query) : service.list(query, user));
    }

    @GetMapping("/{eventId}")
    public ApiSuccessResponse<EventDetailResponse> get(@PathVariable String eventId, HttpServletRequest request) {
        LocalUser user = LocalAuthContext.current(request);
        return ApiSuccessResponse.ok(isMockLocal(user) ? service.get(eventId) : service.get(eventId, user));
    }

    @GetMapping("/{eventId}/contents")
    public ApiSuccessResponse<EventContentPageResponse> contents(
            @PathVariable String eventId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize,
            @RequestParam(defaultValue = "publishedAt") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDirection, HttpServletRequest request) {
        LocalUser user = LocalAuthContext.current(request);
        return ApiSuccessResponse.ok(isMockLocal(user) ? service.contents(eventId, pageNo, pageSize, sortBy, sortDirection)
                : service.contents(eventId, pageNo, pageSize, sortBy, sortDirection, user));
    }

    private boolean isMockLocal(LocalUser user) { return user.userId().startsWith("USR-MOCK-"); }
}
