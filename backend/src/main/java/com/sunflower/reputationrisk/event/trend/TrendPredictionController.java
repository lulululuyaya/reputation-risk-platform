package com.sunflower.reputationrisk.event.trend;

import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/events/{eventCode}")
@Profile({"local","mock-local"})
public class TrendPredictionController {
    private final TrendPredictionService service; private final ObjectProvider<LocalAuthorizationPolicy> access;
    public TrendPredictionController(TrendPredictionService service,ObjectProvider<LocalAuthorizationPolicy> access){this.service=service;this.access=access;}
    @GetMapping("/metrics/timeline") public ApiSuccessResponse<Map<String,Object>> timeline(@PathVariable String eventCode,@RequestParam(required=false) String from,@RequestParam(required=false) String to,@RequestParam(defaultValue="HOUR") String granularity,HttpServletRequest request){requireRead(eventCode,request);return ApiSuccessResponse.ok(service.timeline(eventCode,from,to,granularity));}
    @GetMapping("/prediction/latest") public ApiSuccessResponse<Map<String,Object>> latest(@PathVariable String eventCode,HttpServletRequest request){requireRead(eventCode,request);return ApiSuccessResponse.ok(service.latest(eventCode));}
    @PostMapping("/prediction/recalculate") public ApiSuccessResponse<Map<String,Object>> recalculate(@PathVariable String eventCode,@RequestHeader(value="X-Demo-Operator",defaultValue="TREND_ANALYST") String operator,HttpServletRequest request){LocalUser user=LocalAuthContext.current(request);access.ifAvailable(policy->{policy.requireEventRead(user,eventCode);policy.requireRole(user,"OPINION_ANALYST","RISK_REVIEWER");});return ApiSuccessResponse.ok(service.recalculate(eventCode,operator,false));}
    private void requireRead(String eventCode,HttpServletRequest request){LocalUser user=LocalAuthContext.current(request);access.ifAvailable(policy->policy.requireEventRead(user,eventCode));}
}
