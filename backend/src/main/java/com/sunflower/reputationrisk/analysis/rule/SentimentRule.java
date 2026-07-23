package com.sunflower.reputationrisk.analysis.rule;

import java.util.List;
public final class SentimentRule {
    public String apply(String text, List<RuleEvidence> evidence) {
        int positive = score(text, new String[]{"满意","感谢","方便","好用","解决"}, evidence, "positive");
        int negative = score(text, new String[]{"投诉","垃圾","失望","欺诈","泄露","失败","故障","恶意","不合理"}, evidence, "negative");
        if (negative > positive) return "NEGATIVE"; if (positive > negative) return "POSITIVE"; return "NEUTRAL";
    }
    private int score(String text, String[] words, List<RuleEvidence> evidence, String polarity) { int value=0; for(String word:words) { int index=text.indexOf(word); if(index>=0) { boolean negated=index>=2 && text.substring(Math.max(0,index-2), index).contains("不"); value += negated ? -1 : 1; evidence.add(new RuleEvidence("sentiment."+polarity, "text", word, negated ? "否定词反转" : "词典命中")); }} return value; }
}
