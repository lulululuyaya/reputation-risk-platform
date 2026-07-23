package com.sunflower.reputationrisk.event.adjustment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/** Public API inputs use public event/content identifiers only. */
public final class EventAdjustmentRequest {
    private EventAdjustmentRequest() { }
    public record Split(@NotEmpty List<@NotBlank String> contentCodes, @Size(max = 512) String newEventTitle,
                        @NotBlank @Size(max = 1024) String reason, @NotNull Integer expectedVersion,
                        @NotBlank @Size(max = 128) String idempotencyKey) { }
    public record Merge(@NotBlank String targetEventCode, @NotEmpty List<@NotBlank String> sourceEventCodes,
                        @NotBlank @Size(max = 1024) String reason, @NotEmpty Map<@NotBlank String, @NotNull Integer> expectedVersions,
                        @NotBlank @Size(max = 128) String idempotencyKey) { }
}
