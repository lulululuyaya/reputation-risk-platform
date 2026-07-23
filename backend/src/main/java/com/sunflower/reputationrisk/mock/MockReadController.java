package com.sunflower.reputationrisk.mock;

import com.sunflower.reputationrisk.mock.api.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Profile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/mock")
@Profile("mock-local")
public class MockReadController {
    private final MockReadService service;

    public MockReadController(MockReadService service) {
        this.service = service;
    }

    @GetMapping("/opinions")
    public MockPageResponse<MockOpinionResponse> opinions(
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String platformCode,
            @RequestParam(required = false) String contentTypeCode, @RequestParam(required = false) String groundTruthSentiment,
            @RequestParam(required = false) String groundTruthRiskLevel, @RequestParam(required = false) String eventCode) {
        return service.opinions(page, size, keyword, platformCode, contentTypeCode, groundTruthSentiment, groundTruthRiskLevel, eventCode);
    }

    @GetMapping("/opinions/{id}")
    public MockOpinionResponse opinion(@PathVariable long id) { return service.opinion(id); }

    @GetMapping("/opinions/{id}/comments")
    public List<MockCommentResponse> comments(@PathVariable long id) { return service.comments(id); }

    @GetMapping("/opinions/{id}/metrics")
    public List<MockMetricResponse> metrics(@PathVariable long id) { return service.metrics(id); }

    @GetMapping("/events")
    public MockPageResponse<MockEventResponse> events(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "20") int size,
                                                       @RequestParam(required = false) String riskLevel,
                                                       @RequestParam(required = false) Boolean mediaInvolved,
                                                       @RequestParam(required = false) Boolean crossPlatform) {
        return service.events(page, size, riskLevel, mediaInvolved, crossPlatform);
    }

    @GetMapping("/events/{id}")
    public MockEventDetailResponse event(@PathVariable long id) { return service.event(id); }
}
