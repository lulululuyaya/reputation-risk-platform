package com.sunflower.reputationrisk.analysis.rule;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public final class BusinessCategoryRule {
    private static final Map<String, String[]> WORDS = new LinkedHashMap<>();
    static { WORDS.put("REPAYMENT_METHOD", new String[]{"还款","账单","扣款"}); WORDS.put("INTEREST_FEE", new String[]{"年费","利息","手续费"}); WORDS.put("COLLECTION_METHOD", new String[]{"催收"}); WORDS.put("CREDIT_REPORT_DISPUTE", new String[]{"征信"}); WORDS.put("DATA_LEAK", new String[]{"泄露","个人信息"}); WORDS.put("ACCOUNT_SECURITY", new String[]{"盗刷","验证码","账户安全"}); WORDS.put("QUESTIONABLE_TRANSACTION", new String[]{"非本人交易","疑问交易"}); WORDS.put("TELEMARKETING", new String[]{"电话营销"}); WORDS.put("INSTALLMENT_CARD", new String[]{"分期卡"}); }
    public String apply(String text, List<String> enabled, List<RuleEvidence> evidence) { for (Map.Entry<String,String[]> entry: WORDS.entrySet()) if(enabled.contains(entry.getKey())) for(String word:entry.getValue()) if(text.contains(word)){evidence.add(new RuleEvidence("business-category", "text", word, entry.getKey())); return entry.getKey();} return null; }
}
