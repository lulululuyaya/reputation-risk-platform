package com.sunflower.reputationrisk.opinion.api;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/** Error envelope matching docs/api/openapi.yaml. */
public record ApiErrorResponse(String code, String message, String traceId, String timestamp, List<Detail> details) {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

    public static ApiErrorResponse of(String code, String message, List<Detail> details) {
        return new ApiErrorResponse(code, message, "trc-" + UUID.randomUUID(),
                OffsetDateTime.now(ZoneOffset.ofHours(8)).format(TIMESTAMP), details);
    }

    public record Detail(String field, String reasonCode, String message) { }
}
