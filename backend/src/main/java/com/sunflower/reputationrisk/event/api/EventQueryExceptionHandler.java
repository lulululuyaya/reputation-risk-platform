package com.sunflower.reputationrisk.event.api;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/** Keeps M3-B2 validation/not-found/internal failures in the frozen ErrorEnvelope format. */
@RestControllerAdvice(assignableTypes = EventQueryController.class)
public class EventQueryExceptionHandler {
    @ExceptionHandler(EventNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> notFound(EventNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiErrorResponse.of("RESOURCE_NOT_FOUND", exception.getMessage(), List.of()));
    }

    @ExceptionHandler({ConstraintViolationException.class, IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> validation(Exception exception) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR", "请求参数不合法。",
                List.of(new ApiErrorResponse.Detail("request", "INVALID_FORMAT", exception.getMessage()))));
    }

    @ExceptionHandler(EventDataIntegrityException.class)
    public ResponseEntity<ApiErrorResponse> inconsistentEvent(EventDataIntegrityException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiErrorResponse.of("INTERNAL_ERROR", "事件查询数据不完整。", List.of()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorResponse> unexpected(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiErrorResponse.of("INTERNAL_ERROR", "事件查询失败。", List.of()));
    }
}
