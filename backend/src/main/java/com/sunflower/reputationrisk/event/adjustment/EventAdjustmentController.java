package com.sunflower.reputationrisk.event.adjustment;

import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1/events")
public class EventAdjustmentController {
    private final EventAdjustmentService service;
    public EventAdjustmentController(EventAdjustmentService service) { this.service=service; }
    @PostMapping("/{eventCode}/split/preview")
    public ApiSuccessResponse<EventAdjustmentResponse.Preview> splitPreview(@PathVariable String eventCode, @Valid @RequestBody EventAdjustmentRequest.Split request, HttpServletRequest http) {
        return ApiSuccessResponse.ok(service.splitPreview(eventCode,request,LocalAuthContext.current(http)));
    }
    @PostMapping("/{eventCode}/split")
    public ApiSuccessResponse<EventAdjustmentResponse.Result> split(@PathVariable String eventCode, @Valid @RequestBody EventAdjustmentRequest.Split request, HttpServletRequest http) {
        return ApiSuccessResponse.ok(service.split(eventCode,request,LocalAuthContext.current(http)));
    }
    @PostMapping("/merge/preview")
    public ApiSuccessResponse<EventAdjustmentResponse.Preview> mergePreview(@Valid @RequestBody EventAdjustmentRequest.Merge request, HttpServletRequest http) {
        return ApiSuccessResponse.ok(service.mergePreview(request,LocalAuthContext.current(http)));
    }
    @PostMapping("/merge")
    public ApiSuccessResponse<EventAdjustmentResponse.Result> merge(@Valid @RequestBody EventAdjustmentRequest.Merge request, HttpServletRequest http) {
        return ApiSuccessResponse.ok(service.merge(request,LocalAuthContext.current(http)));
    }
}
