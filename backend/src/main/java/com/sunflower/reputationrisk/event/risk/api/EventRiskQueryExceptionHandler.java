package com.sunflower.reputationrisk.event.risk.api;

import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentMappingException;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentNotFoundException;
import com.sunflower.reputationrisk.event.risk.query.EventRiskEventNotFoundException;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.List;

/** ErrorEnvelope mapping for the M4 read contract. */
@RestControllerAdvice(assignableTypes = EventRiskQueryController.class)
public class EventRiskQueryExceptionHandler {
    @ExceptionHandler({EventRiskEventNotFoundException.class, EventRiskAssessmentNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> notFound(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiErrorResponse.of("RESOURCE_NOT_FOUND", exception.getMessage(), List.of()));
    }
    @ExceptionHandler({IllegalArgumentException.class, ConstraintViolationException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> invalid(Exception exception) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR", "请求参数不合法。",
                List.of(new ApiErrorResponse.Detail("request", "INVALID_FORMAT", exception.getMessage()))));
    }
    @ExceptionHandler(EventRiskAssessmentMappingException.class)
    public ResponseEntity<ApiErrorResponse> corruptAudit(EventRiskAssessmentMappingException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiErrorResponse.of("INTERNAL_ERROR", "风险评估审计数据异常。", List.of()));
    }
}
