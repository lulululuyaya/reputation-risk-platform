package com.sunflower.reputationrisk.opinion.api;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice(assignableTypes = OpinionQueryController.class)
public class OpinionQueryExceptionHandler {
    @ExceptionHandler(OpinionNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> notFound(OpinionNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiErrorResponse.of("RESOURCE_NOT_FOUND", exception.getMessage(), List.of()));
    }

    @ExceptionHandler({ConstraintViolationException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiErrorResponse> validation(RuntimeException exception) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR", "请求参数不合法。",
                List.of(new ApiErrorResponse.Detail("request", "INVALID_FORMAT", exception.getMessage()))));
    }
}
