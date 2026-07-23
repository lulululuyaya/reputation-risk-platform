package com.sunflower.reputationrisk.event.adjustment;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.List;

@RestControllerAdvice(assignableTypes = EventAdjustmentController.class)
public class EventAdjustmentExceptionHandler {
    @ExceptionHandler(EventAdjustmentException.class)
    ResponseEntity<ApiErrorResponse> adjustment(EventAdjustmentException e) {
        HttpStatus status=switch(e.kind()){case FORBIDDEN->HttpStatus.FORBIDDEN;case NOT_FOUND->HttpStatus.NOT_FOUND;case CONFLICT->HttpStatus.CONFLICT;};
        String code=switch(e.kind()){case FORBIDDEN->"ACCESS_DENIED";case NOT_FOUND->"RESOURCE_NOT_FOUND";case CONFLICT->"VERSION_CONFLICT";};
        return ResponseEntity.status(status).body(ApiErrorResponse.of(code,e.getMessage(),List.of()));
    }
    @ExceptionHandler({IllegalArgumentException.class, ConstraintViolationException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ApiErrorResponse> invalid(Exception e) { return ResponseEntity.badRequest().body(ApiErrorResponse.of("VALIDATION_ERROR","请求参数不合法。",List.of(new ApiErrorResponse.Detail("request","INVALID_FORMAT",e.getMessage())))); }
}
