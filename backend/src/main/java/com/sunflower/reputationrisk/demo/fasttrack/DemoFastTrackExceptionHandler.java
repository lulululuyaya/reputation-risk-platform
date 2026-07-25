package com.sunflower.reputationrisk.demo.fasttrack;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import java.util.List;
@RestControllerAdvice(assignableTypes=DemoFastTrackController.class)
class DemoFastTrackExceptionHandler {
 @ExceptionHandler(AccessDeniedException.class) ResponseEntity<ApiErrorResponse> denied(AccessDeniedException e){return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).body(ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of()));}
 @ExceptionHandler(AuthorizationDeniedException.class) ResponseEntity<ApiErrorResponse> authorizationDenied(AuthorizationDeniedException e){return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).body(ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of()));}
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ApiErrorResponse> invalid(IllegalArgumentException e){return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR",e.getMessage(),List.of()));}
 @ExceptionHandler(RuntimeException.class) ResponseEntity<ApiErrorResponse> internal(RuntimeException e){return ResponseEntity.internalServerError().body(ApiErrorResponse.of("INTERNAL_ERROR","Demo Fast Track 查询或生成失败。",List.of()));}
}
