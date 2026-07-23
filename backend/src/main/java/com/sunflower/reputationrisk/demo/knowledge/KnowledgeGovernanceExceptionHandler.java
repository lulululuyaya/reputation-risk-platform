package com.sunflower.reputationrisk.demo.knowledge;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
@RestControllerAdvice(assignableTypes=KnowledgeGovernanceController.class)
class KnowledgeGovernanceExceptionHandler {
 private static final Logger log=LoggerFactory.getLogger(KnowledgeGovernanceExceptionHandler.class);
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ApiErrorResponse> invalid(IllegalArgumentException e){return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR",e.getMessage(),List.of()));}
 @ExceptionHandler(RuntimeException.class) ResponseEntity<ApiErrorResponse> internal(RuntimeException e){log.error("knowledge governance operation failed",e);return ResponseEntity.internalServerError().body(ApiErrorResponse.of("INTERNAL_ERROR","知识治理操作失败。",List.of()));}
}
