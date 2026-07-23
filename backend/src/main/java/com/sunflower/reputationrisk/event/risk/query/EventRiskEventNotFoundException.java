package com.sunflower.reputationrisk.event.risk.query;

public final class EventRiskEventNotFoundException extends RuntimeException {
    public EventRiskEventNotFoundException(EventPublicId eventId) {
        super("事件不存在：" + eventId.value());
    }
}
