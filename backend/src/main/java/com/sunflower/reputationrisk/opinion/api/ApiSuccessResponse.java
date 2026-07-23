package com.sunflower.reputationrisk.opinion.api;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Shared API First success envelope for the formal opinion query boundary. */
public record ApiSuccessResponse<T>(String code, String message, String traceId, String timestamp, T data) {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

    public static <T> ApiSuccessResponse<T> ok(T data) {
        return new ApiSuccessResponse<>("SUCCESS", "OK", "trc-" + UUID.randomUUID(),
                OffsetDateTime.now(ZoneOffset.ofHours(8)).format(TIMESTAMP), data);
    }
}
