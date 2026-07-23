package com.sunflower.reputationrisk.analysis.rule;

import java.util.List;
public final class ContentTypeRule {
    public String apply(String text, List<RuleEvidence> evidence) {
        if (hit(text, "官方回应|本行回复|太阳花银行回应", "OFFICIAL_RESPONSE", evidence)) return "OFFICIAL_RESPONSE";
        if (hit(text, "投诉|12315|客服不处理|维权", "COMPLAINT_RECORD", evidence)) return "COMPLAINT_RECORD";
        if (hit(text, "记者|报道|媒体|新闻", "NEWS_REPORT", evidence)) return "NEWS_REPORT";
        if (hit(text, "请问|怎么还|如何还", "QUESTION_ANSWER", evidence)) return "QUESTION_ANSWER";
        if (hit(text, "优惠活动|立即办理|限时", "MARKETING_PROMOTION", evidence)) return "MARKETING_PROMOTION";
        return "USER_POST";
    }
    private boolean hit(String text, String words, String result, List<RuleEvidence> evidence) { for(String word:words.split("\\|")) if(text.contains(word)){ evidence.add(new RuleEvidence("content-type", "text", word, result)); return true;} return false; }
}
