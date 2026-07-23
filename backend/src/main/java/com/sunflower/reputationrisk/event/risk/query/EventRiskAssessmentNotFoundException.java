package com.sunflower.reputationrisk.event.risk.query;

public final class EventRiskAssessmentNotFoundException extends RuntimeException {
    public EventRiskAssessmentNotFoundException(EventPublicId eventId) {
        super("事件尚无风险评估：" + eventId.value());
    }
}
