package com.sunflower.reputationrisk.opinion.api;

import com.sunflower.reputationrisk.opinion.query.OpinionQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1/opinions")
public class OpinionQueryController {
    private final OpinionQueryService service;

    public OpinionQueryController(OpinionQueryService service) { this.service = service; }

    @GetMapping
    public ApiSuccessResponse<OpinionPageResponse> list(
            @RequestParam(defaultValue = "1") @Min(1) int pageNo,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String platformCode,
            @RequestParam(required = false) String businessCategoryCode,
            @RequestParam(required = false) String currentRiskLevel,
            @RequestParam(required = false) String potentialRiskLevel,
            @RequestParam(required = false) String analysisStatus,
            @RequestParam(required = false) String eventId,
            @RequestParam(defaultValue = "publishedAt,desc") String sort
    ) {
        return ApiSuccessResponse.ok(service.list(pageNo, pageSize, keyword, platformCode, businessCategoryCode,
                currentRiskLevel, potentialRiskLevel, analysisStatus, eventId, sort));
    }

    @GetMapping("/{id}")
    public ApiSuccessResponse<OpinionDetailResponse> get(@PathVariable("id") String contentId) {
        return ApiSuccessResponse.ok(service.get(contentId));
    }
}
