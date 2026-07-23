package com.sunflower.reputationrisk.demo.fasttrack;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestControllerAdvice(assignableTypes=DemoFastTrackController.class)
class DemoFastTrackExceptionHandler {
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ApiErrorResponse> invalid(IllegalArgumentException e){return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR",e.getMessage(),List.of()));}
 @ExceptionHandler(RuntimeException.class) ResponseEntity<ApiErrorResponse> internal(RuntimeException e){return ResponseEntity.internalServerError().body(ApiErrorResponse.of("INTERNAL_ERROR","Demo Fast Track 查询或生成失败。",List.of()));}
}
