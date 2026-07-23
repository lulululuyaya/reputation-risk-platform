package com.sunflower.reputationrisk.handling.recommendation;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;
import org.springframework.context.annotation.Profile;
import java.util.List;
import java.util.NoSuchElementException;

@Profile({"local","mock-local"}) @RestControllerAdvice(assignableTypes=HandlingRecommendationController.class)
public class HandlingRecommendationExceptionHandler {
    @ExceptionHandler(NoSuchElementException.class) @ResponseStatus(HttpStatus.NOT_FOUND) ApiErrorResponse notFound(NoSuchElementException exception){return ApiErrorResponse.of("RESOURCE_NOT_FOUND",exception.getMessage(),List.of());}
    @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) ApiErrorResponse invalid(IllegalArgumentException exception){return ApiErrorResponse.of("VALIDATION_ERROR",exception.getMessage(),List.of());}
}
