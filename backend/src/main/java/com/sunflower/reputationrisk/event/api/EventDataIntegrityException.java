package com.sunflower.reputationrisk.event.api;

public class EventDataIntegrityException extends RuntimeException {
    public EventDataIntegrityException(String eventId, String detail) { super("事件 " + eventId + " 数据异常：" + detail); }
}
