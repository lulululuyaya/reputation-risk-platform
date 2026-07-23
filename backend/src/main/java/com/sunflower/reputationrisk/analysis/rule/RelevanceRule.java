package com.sunflower.reputationrisk.analysis.rule;

import java.util.List;

public final class RelevanceRule {
    private static final List<String> BRAND = List.of("太阳花银行", "太阳花信用卡", "太阳花卡");
    private static final List<String> BUSINESS = List.of("信用卡", "账单", "还款", "年费", "征信", "额度", "分期", "催收", "银行卡");
    private static final List<String> IRRELEVANT = List.of("旅游攻略", "美食探店", "天气预报", "明星八卦");
    public boolean apply(String text, List<RuleEvidence> evidence) {
        for (String word : IRRELEVANT) if (text.contains(word)) { evidence.add(new RuleEvidence("relevance.irrelevant", "text", word, "明确无关主题")); return false; }
        boolean brand = match(text, BRAND, "relevance.brand", evidence);
        boolean business = match(text, BUSINESS, "relevance.business", evidence);
        return brand || (business && text.contains("太阳花"));
    }
    private boolean match(String text, List<String> words, String rule, List<RuleEvidence> evidence) { for (String word : words) if (text.contains(word)) { evidence.add(new RuleEvidence(rule, "text", word, "关键词命中")); return true; } return false; }
}
