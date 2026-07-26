package com.sunflower.reputationrisk.report;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@Profile({"local","mock-local"})
@RestControllerAdvice(assignableTypes = DailyReportController.class)
class DailyReportExceptionHandler {
    @ExceptionHandler(DailyReportException.class)
    ResponseEntity<ApiErrorResponse> handle(DailyReportException e) {
        return ResponseEntity.status(e.status).body(ApiErrorResponse.of(e.code, e.getMessage(), List.of()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> denied(AccessDeniedException e) {
        return ResponseEntity.status(403).body(ApiErrorResponse.of("ACCESS_DENIED", "当前账户没有全局日报权限。", List.of()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> other(Exception e) {
        return ResponseEntity.status(500).body(ApiErrorResponse.of("INTERNAL_ERROR", "日报服务暂不可用。", List.of()));
    }
}
