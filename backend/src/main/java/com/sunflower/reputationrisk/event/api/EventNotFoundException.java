package com.sunflower.reputationrisk.event.api;

public class EventNotFoundException extends RuntimeException {
    public EventNotFoundException(String eventId) { super("事件不存在：" + eventId); }
}
