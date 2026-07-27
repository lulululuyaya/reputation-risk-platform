package com.sunflower.reputationrisk.handling.recommendation;

import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.*;

@RestController @Profile({"local","mock-local"}) @RequestMapping("/api/v1")
public class HandlingRecommendationController {
    private final HandlingRecommendationService service; private final ObjectProvider<LocalAuthorizationPolicy> access;
    public HandlingRecommendationController(HandlingRecommendationService service,ObjectProvider<LocalAuthorizationPolicy> access){this.service=service;this.access=access;}
    @PostMapping("/events/{eventId}/handling-recommendations/generate") @PreAuthorize("@localSecurity.canActOnEvent(authentication,#eventId,'OPINION_ANALYST,RISK_REVIEWER,BUSINESS_HANDLER,CONSUMER_PROTECTION,BRAND_PR,LEGAL_COMPLIANCE,MANAGER')") public ApiSuccessResponse<Map<String,Object>> generate(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_RECOMMENDATION_OPERATOR") String operator){return ApiSuccessResponse.ok(service.generate(eventId,safe(body),operator));}
    @GetMapping("/events/{eventId}/handling-recommendations/latest") @PreAuthorize("@localSecurity.canReadEvent(authentication,#eventId)") public ApiSuccessResponse<Map<String,Object>> latest(@PathVariable String eventId){return ApiSuccessResponse.ok(service.latest(eventId));}
    @GetMapping("/events/{eventId}/handling-recommendations") @PreAuthorize("@localSecurity.canReadEvent(authentication,#eventId)") public ApiSuccessResponse<List<Map<String,Object>>> history(@PathVariable String eventId,@RequestParam(defaultValue="1") int pageNo,@RequestParam(defaultValue="20") int pageSize){return ApiSuccessResponse.ok(service.history(eventId,pageNo,pageSize));}
    @GetMapping("/events/{eventId}/handling-recommendations/{recommendationId}/tool-calls") @PreAuthorize("@localSecurity.canReadEvent(authentication,#eventId)") public ApiSuccessResponse<Map<String,Object>> toolCalls(@PathVariable String eventId,@PathVariable String recommendationId){return ApiSuccessResponse.ok(service.toolCalls(eventId,recommendationId));}
    @GetMapping("/handling-recommendations/{recommendationId}") public ApiSuccessResponse<Map<String,Object>> one(@PathVariable String recommendationId){return ApiSuccessResponse.ok(service.one(recommendationId));}
    @GetMapping("/handling-plan-drafts/{planDraftId}") public ApiSuccessResponse<Map<String,Object>> planDraft(@PathVariable String planDraftId,HttpServletRequest request){Map<String,Object> draft=service.planDraft(planDraftId);access.ifAvailable(policy->policy.requireEventRead(LocalAuthContext.current(request),String.valueOf(draft.get("eventCode"))));return ApiSuccessResponse.ok(draft);}
    @PostMapping("/handling-recommendations/{recommendationId}/adopt") public ApiSuccessResponse<Map<String,Object>> adopt(@PathVariable String recommendationId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_RECOMMENDATION_OPERATOR") String operator){return ApiSuccessResponse.ok(service.adopt(recommendationId,safe(body),operator));}
    @PostMapping("/handling-recommendations/{recommendationId}/reject") public ApiSuccessResponse<Map<String,Object>> reject(@PathVariable String recommendationId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_RECOMMENDATION_OPERATOR") String operator){return ApiSuccessResponse.ok(service.reject(recommendationId,safe(body),operator));}
    private Map<String,Object> safe(Map<String,Object> value){return value==null?Map.of():value;}
}
