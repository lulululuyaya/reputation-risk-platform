package com.sunflower.reputationrisk.assistant.api;

import com.sunflower.reputationrisk.assistant.AssistantAccessDeniedException;
import com.sunflower.reputationrisk.assistant.AssistantDisabledException;
import com.sunflower.reputationrisk.event.api.EventNotFoundException;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/** Keeps assistant validation, access, and missing-resource failures in the common ErrorEnvelope format. */
@RestControllerAdvice(assignableTypes = AssistantChatController.class)
public class AssistantChatExceptionHandler {
    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiErrorResponse> validation(Exception exception) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR", "助手请求参数不合法。",
                List.of(new ApiErrorResponse.Detail("request", "INVALID_FORMAT", exception.getMessage()))));
    }

    @ExceptionHandler(AssistantAccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> denied(AssistantAccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.of("ACCESS_DENIED", "当前身份无权访问该助手上下文资源。",
                List.of(new ApiErrorResponse.Detail("resourcePublicId", "OUT_OF_SCOPE", exception.getMessage()))));
    }

    @ExceptionHandler(EventNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> notFound(EventNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.of("RESOURCE_NOT_FOUND", "助手上下文资源不存在。", List.of()));
    }

    @ExceptionHandler(AssistantDisabledException.class)
    public ResponseEntity<ApiErrorResponse> disabled(AssistantDisabledException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiErrorResponse.of("DEPENDENCY_UNAVAILABLE", exception.getMessage(), List.of()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorResponse> unexpected(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiErrorResponse.of("INTERNAL_ERROR", "助手暂时无法生成回答。", List.of()));
    }
}
