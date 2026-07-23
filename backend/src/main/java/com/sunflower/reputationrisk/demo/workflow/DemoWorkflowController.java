package com.sunflower.reputationrisk.demo.workflow;

import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.demo.fasttrack.DemoFastTrackService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Fast Track API: no identity system yet; X-Demo-Operator is explicitly a demo-only actor. */
@RestController
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1")
public class DemoWorkflowController {
    private final DemoWorkflowService service; private final DemoFastTrackService fastTrack;
    public DemoWorkflowController(DemoWorkflowService service, DemoFastTrackService fastTrack) { this.service = service; this.fastTrack=fastTrack; }
    @GetMapping("/events/{eventId}/workflow") public ApiSuccessResponse<Map<String,Object>> overview(@PathVariable String eventId) { return ApiSuccessResponse.ok(service.overview(eventId)); }
    @GetMapping("/events/{eventId}/reviews/latest") public ApiSuccessResponse<Map<String,Object>> review(@PathVariable String eventId) { return ApiSuccessResponse.ok(service.latestReview(eventId)); }
    @PostMapping("/events/{eventId}/reviews") public ApiSuccessResponse<Map<String,Object>> review(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_REVIEWER") String operator) { return ApiSuccessResponse.ok(service.submitReview(eventId,safe(body),operator)); }
    @PostMapping("/events/{eventId}/routing/recommend") public ApiSuccessResponse<Map<String,Object>> recommend(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body) { return ApiSuccessResponse.ok(service.recommend(eventId,safe(body))); }
    @PostMapping("/events/{eventId}/routing/confirm") public ApiSuccessResponse<Map<String,Object>> confirm(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_ROUTER") String operator) { return ApiSuccessResponse.ok(service.confirmRouting(eventId,safe(body),operator)); }
    @GetMapping("/events/{eventId}/routing/latest") public ApiSuccessResponse<Map<String,Object>> routing(@PathVariable String eventId) { return ApiSuccessResponse.ok(service.latestRouting(eventId)); }
    @PostMapping("/events/{eventId}/work-orders") public ApiSuccessResponse<Map<String,Object>> createWorkOrder(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_OPERATOR") String operator) { return ApiSuccessResponse.ok(service.createWorkOrder(eventId,safe(body),operator)); }
    @GetMapping("/events/{eventId}/work-orders") public ApiSuccessResponse<List<Map<String,Object>>> workOrders(@PathVariable String eventId) { return ApiSuccessResponse.ok(service.workOrders(eventId)); }
    @GetMapping("/work-orders/{workOrderId}") public ApiSuccessResponse<Map<String,Object>> workOrder(@PathVariable String workOrderId,HttpServletRequest request) { return ApiSuccessResponse.ok(fastTrack.workOrder(workOrderId, LocalAuthContext.current(request))); }
    @PostMapping("/work-orders/{workOrderId}/reassign") public ApiSuccessResponse<Map<String,Object>> reassign(@PathVariable String workOrderId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_OPERATOR") String operator,HttpServletRequest request) { return ApiSuccessResponse.ok(service.reassign(workOrderId,safe(body),operator,LocalAuthContext.current(request))); }
    @PostMapping("/work-orders/{workOrderId}/accept") public ApiSuccessResponse<Map<String,Object>> accept(@PathVariable String workOrderId,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_HANDLER") String operator) { return ApiSuccessResponse.ok(service.accept(workOrderId,operator)); }
    @PostMapping("/work-orders/{workOrderId}/start") public ApiSuccessResponse<Map<String,Object>> start(@PathVariable String workOrderId,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_HANDLER") String operator) { return ApiSuccessResponse.ok(service.start(workOrderId,operator)); }
    @PostMapping("/work-orders/{workOrderId}/feedback") public ApiSuccessResponse<Map<String,Object>> feedback(@PathVariable String workOrderId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_HANDLER") String operator) { return ApiSuccessResponse.ok(service.feedback(workOrderId,safe(body),operator)); }
    @PostMapping("/work-orders/{workOrderId}/complete") public ApiSuccessResponse<Map<String,Object>> complete(@PathVariable String workOrderId,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_HANDLER") String operator) { return ApiSuccessResponse.ok(service.complete(workOrderId,operator)); }
    @PostMapping("/work-orders/{workOrderId}/cancellation-requests") public ApiSuccessResponse<Map<String,Object>> requestCancellation(@PathVariable String workOrderId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_HANDLER") String operator,HttpServletRequest request) { LocalUser user=LocalAuthContext.current(request); return ApiSuccessResponse.ok(service.requestCancellation(workOrderId,safe(body),operator,user)); }
    @PostMapping("/work-orders/{workOrderId}/cancellations/{cancellationId}/confirm") public ApiSuccessResponse<Map<String,Object>> confirmCancellation(@PathVariable String workOrderId,@PathVariable String cancellationId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_MANAGER") String operator,HttpServletRequest request) { LocalUser user=LocalAuthContext.current(request); return ApiSuccessResponse.ok(service.confirmCancellation(workOrderId,cancellationId,safe(body),operator,user)); }
    @PostMapping("/work-orders/{workOrderId}/cancellations/{cancellationId}/reject") public ApiSuccessResponse<Map<String,Object>> rejectCancellation(@PathVariable String workOrderId,@PathVariable String cancellationId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_MANAGER") String operator,HttpServletRequest request) { LocalUser user=LocalAuthContext.current(request); return ApiSuccessResponse.ok(service.rejectCancellation(workOrderId,cancellationId,safe(body),operator,user)); }
    @PostMapping("/events/{eventId}/observe") public ApiSuccessResponse<Map<String,Object>> observe(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_OPERATOR") String operator) { return ApiSuccessResponse.ok(service.observe(eventId,safe(body),operator)); }
    @PostMapping("/events/{eventId}/close") public ApiSuccessResponse<Map<String,Object>> close(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_OPERATOR") String operator) { return ApiSuccessResponse.ok(service.close(eventId,safe(body),operator)); }
    @PostMapping("/events/{eventId}/reopen") public ApiSuccessResponse<Map<String,Object>> reopen(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_OPERATOR") String operator) { return ApiSuccessResponse.ok(service.reopen(eventId,safe(body),operator)); }
    @GetMapping("/events/{eventId}/timeline") public ApiSuccessResponse<List<Map<String,Object>>> timeline(@PathVariable String eventId) { return ApiSuccessResponse.ok(service.timeline(eventId)); }
    private Map<String,Object> safe(Map<String,Object> body) { return body==null?Map.of():body; }
}
