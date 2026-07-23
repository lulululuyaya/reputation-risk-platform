package com.sunflower.reputationrisk.demo.knowledge;

import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import com.sunflower.reputationrisk.demo.knowledge.rag.KnowledgeHybridSearchService;
import com.sunflower.reputationrisk.demo.knowledge.rag.KnowledgeVectorIndexService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@Profile({"local","mock-local"})
@RequestMapping("/api/v1")
public class KnowledgeGovernanceController {
    private final KnowledgeGovernanceService service;
    private final KnowledgeHybridSearchService hybrid;
    private final KnowledgeVectorIndexService vectorIndex;
    public KnowledgeGovernanceController(KnowledgeGovernanceService service, KnowledgeHybridSearchService hybrid, KnowledgeVectorIndexService vectorIndex){this.service=service;this.hybrid=hybrid;this.vectorIndex=vectorIndex;}
    @PatchMapping("/knowledge-candidates/{candidateId}") public ApiSuccessResponse<Map<String,Object>> edit(@PathVariable String candidateId,@RequestBody Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_KNOWLEDGE_EDITOR")String operator){return ApiSuccessResponse.ok(service.edit(candidateId,body,operator));}
    @PostMapping("/knowledge-candidates/{candidateId}/{action:submit|approve|reject|return|archive}") public ApiSuccessResponse<Map<String,Object>> transition(@PathVariable String candidateId,@PathVariable String action,@RequestBody(required=false)Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_KNOWLEDGE_REVIEWER")String operator){String normalized=switch(action){case "submit"->"SUBMIT";case "approve"->"APPROVE";case "reject"->"REJECT";case "return"->"RETURN_FOR_EDIT";default->"ARCHIVE";};return ApiSuccessResponse.ok(service.transition(candidateId,normalized,body==null?null:String.valueOf(body.getOrDefault("comment",null)),operator));}
    @PostMapping("/knowledge-candidates/{candidateId}/publish") public ApiSuccessResponse<Map<String,Object>> publish(@PathVariable String candidateId,@RequestBody(required=false)Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_KNOWLEDGE_PUBLISHER")String operator){return ApiSuccessResponse.ok(service.publish(candidateId,body==null?null:String.valueOf(body.getOrDefault("comment",null)),operator));}
    @GetMapping("/knowledge-candidates/{candidateId}/reviews") public ApiSuccessResponse<List<Map<String,Object>>> reviews(@PathVariable String candidateId){return ApiSuccessResponse.ok(service.reviews(candidateId));}
    @PostMapping("/cases/{caseId}/sop-candidates") public ApiSuccessResponse<Map<String,Object>> sopCandidate(@PathVariable String caseId,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_KNOWLEDGE_EDITOR")String operator){return ApiSuccessResponse.ok(service.createSopCandidate(caseId,operator));}
    @GetMapping("/cases") public ApiSuccessResponse<List<Map<String,Object>>> cases(){return ApiSuccessResponse.ok(service.cases());}
    @GetMapping("/cases/{caseId}") public ApiSuccessResponse<Map<String,Object>> caseOne(@PathVariable String caseId){return ApiSuccessResponse.ok(service.caseDetail(caseId));}
    @GetMapping("/cases/{caseId}/versions") public ApiSuccessResponse<List<Map<String,Object>>> caseVersions(@PathVariable String caseId){return ApiSuccessResponse.ok((List<Map<String,Object>>)service.caseDetail(caseId).get("versions"));}
    @GetMapping("/cases/{caseId}/sources") public ApiSuccessResponse<List<Map<String,Object>>> caseSources(@PathVariable String caseId){return ApiSuccessResponse.ok((List<Map<String,Object>>)service.caseDetail(caseId).get("sources"));}
    @GetMapping("/sops") public ApiSuccessResponse<List<Map<String,Object>>> sops(){return ApiSuccessResponse.ok(service.sops());}
    @GetMapping("/sops/{sopId}") public ApiSuccessResponse<Map<String,Object>> sopOne(@PathVariable String sopId){return ApiSuccessResponse.ok(service.sopDetail(sopId));}
    @GetMapping("/sops/{sopId}/versions") public ApiSuccessResponse<List<Map<String,Object>>> sopVersions(@PathVariable String sopId){return ApiSuccessResponse.ok(List.of(service.sopDetail(sopId)));}
    @GetMapping("/sops/{sopId}/versions/{versionId}") public ApiSuccessResponse<Map<String,Object>> sopVersion(@PathVariable String sopId,@PathVariable String versionId){return ApiSuccessResponse.ok(service.sopDetail(sopId));}
    @GetMapping("/sops/{sopId}/sources") public ApiSuccessResponse<List<Map<String,Object>>> sopSources(@PathVariable String sopId){return ApiSuccessResponse.ok((List<Map<String,Object>>)service.sopDetail(sopId).get("sources"));}
    @PostMapping("/knowledge/search") public ApiSuccessResponse<Map<String,Object>> search(@RequestBody(required=false)Map<String,Object> request){return ApiSuccessResponse.ok(hybrid.search(request==null?Map.of():request));}
    @PostMapping("/events/{eventId}/knowledge/search") public ApiSuccessResponse<Map<String,Object>> eventSearch(@PathVariable String eventId,@RequestBody(required=false)Map<String,Object> request){Map<String,Object> query=new LinkedHashMap<>(request==null?Map.of():request);query.put("eventCode",eventId);return ApiSuccessResponse.ok(hybrid.search(query));}
    @PostMapping("/knowledge/vector-index/rebuild") public ApiSuccessResponse<Map<String,Object>> rebuild(){return ApiSuccessResponse.ok(vectorIndex.rebuild());}
    @GetMapping("/knowledge/vector-index/status") public ApiSuccessResponse<Map<String,Object>> indexStatus(){return ApiSuccessResponse.ok(vectorIndex.status());}
}
