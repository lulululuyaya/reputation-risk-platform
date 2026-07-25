package com.sunflower.reputationrisk.multiagent;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;import org.springframework.context.annotation.Profile;import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;import org.springframework.security.access.AccessDeniedException;import org.springframework.security.authorization.AuthorizationDeniedException;import java.util.*;
@Profile({"local","mock-local"}) @RestControllerAdvice(assignableTypes=EventMultiAgentController.class)
public class EventMultiAgentExceptionHandler {
    @ExceptionHandler(AccessDeniedException.class) @ResponseStatus(HttpStatus.FORBIDDEN) ApiErrorResponse denied(AccessDeniedException e){return ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of());}
    @ExceptionHandler(AuthorizationDeniedException.class) @ResponseStatus(HttpStatus.FORBIDDEN) ApiErrorResponse authorizationDenied(AuthorizationDeniedException e){return ApiErrorResponse.of("ACCESS_DENIED","当前账户无权访问该资源。",List.of());}
    @ExceptionHandler(NoSuchElementException.class) @ResponseStatus(HttpStatus.NOT_FOUND) ApiErrorResponse missing(NoSuchElementException e){return ApiErrorResponse.of("RESOURCE_NOT_FOUND",e.getMessage(),List.of());}
    @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) ApiErrorResponse invalid(IllegalArgumentException e){return ApiErrorResponse.of("VALIDATION_ERROR",e.getMessage(),List.of());}
    @ExceptionHandler(RuntimeException.class) @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR) ApiErrorResponse failure(RuntimeException e){return ApiErrorResponse.of("INTERNAL_ERROR","多Agent研判失败。",List.of());}
}
