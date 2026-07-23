package com.sunflower.reputationrisk.event.risk.query;

import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;

/** API-facing event identifier; persistence resolution is intentionally deferred until the ID migration is frozen. */
public record EventPublicId(String value) {
    public EventPublicId {
        try {
            if (value == null || !value.startsWith("EVT-")) throw new IllegalArgumentException();
            PublicIdCodec.decode(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("eventId is invalid");
        }
    }
}
