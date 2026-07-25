package com.sunflower.reputationrisk.demo.workflow;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import java.util.List;

@RestControllerAdvice(assignableTypes = DemoWorkflowController.class)
public class DemoWorkflowExceptionHandler {
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> denied(AccessDeniedException error) { return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of())); }
    @ExceptionHandler(AuthorizationDeniedException.class)
    ResponseEntity<ApiErrorResponse> authorizationDenied(AuthorizationDeniedException error) { return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of())); }
    @ExceptionHandler(DemoWorkflowNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound(DemoWorkflowNotFoundException error) { return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.of("RESOURCE_NOT_FOUND",error.getMessage(),List.of())); }
    @ExceptionHandler({IllegalArgumentException.class,IllegalStateException.class})
    ResponseEntity<ApiErrorResponse> invalid(RuntimeException error) { return ResponseEntity.badRequest().body(ApiErrorResponse.of("STATE_TRANSITION_NOT_ALLOWED",error.getMessage(),List.of())); }
    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ApiErrorResponse> unexpected(RuntimeException error) { return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiErrorResponse.of("INTERNAL_ERROR","Demo 工作流操作失败。",List.of())); }
}
