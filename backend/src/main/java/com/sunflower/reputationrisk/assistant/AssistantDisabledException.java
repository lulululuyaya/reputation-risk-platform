package com.sunflower.reputationrisk.assistant;

public final class AssistantDisabledException extends RuntimeException {
    public AssistantDisabledException() {
        super("招小喵助手当前未启用。");
    }
}
