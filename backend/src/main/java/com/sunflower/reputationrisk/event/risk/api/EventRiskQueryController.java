package com.sunflower.reputationrisk.event.risk.api;

import com.sunflower.reputationrisk.event.risk.query.EventPublicId;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentQueryService;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Formal M4 read boundary; no endpoint here computes or writes a risk assessment. */
@RestController
@Validated
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1/events/{eventId}/risk-assessments")
public class EventRiskQueryController {
    private final EventRiskAssessmentQueryService service;
    public EventRiskQueryController(EventRiskAssessmentQueryService service) { this.service = service; }

    @GetMapping("/latest")
    public ApiSuccessResponse<EventRiskAssessmentResponse> latest(@PathVariable String eventId) {
        return ApiSuccessResponse.ok(service.latest(new EventPublicId(eventId)));
    }

    @GetMapping
    public ApiSuccessResponse<EventRiskAssessmentPageResponse> history(@PathVariable String eventId,
                                                                        @RequestParam(defaultValue = "1") @Min(1) int pageNo,
                                                                        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize,
                                                                        @RequestParam(defaultValue = "DESC") String sortDirection) {
        return ApiSuccessResponse.ok(service.history(new EventPublicId(eventId), pageNo, pageSize, sortDirection));
    }
}
