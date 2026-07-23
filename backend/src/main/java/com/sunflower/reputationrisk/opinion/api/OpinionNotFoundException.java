package com.sunflower.reputationrisk.opinion.api;

public class OpinionNotFoundException extends RuntimeException {
    public OpinionNotFoundException(String contentId) { super("未找到舆情内容：" + contentId); }
}
