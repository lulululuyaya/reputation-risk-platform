package com.sunflower.reputationrisk.analysis.rule;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public final class SemanticRiskRule {
    public Map<String, Boolean> apply(String text, long latest, long previous, List<RuleEvidence> evidence) {
        Map<String, Boolean> signals = new LinkedHashMap<>();
        add(signals,"consumerRightsRisk",text,"维权|投诉|不合理",evidence); add(signals,"legalRisk",text,"起诉|违法|律师",evidence); add(signals,"regulatoryRisk",text,"监管|12315|银保监",evidence); add(signals,"dataSecurityRisk",text,"泄露|个人信息",evidence); add(signals,"fundSecurityRisk",text,"盗刷|资金安全",evidence); add(signals,"suspectedFraudRisk",text,"诈骗|欺诈|冒充",evidence); add(signals,"misleadingMarketingRisk",text,"误导|虚假宣传",evidence); add(signals,"collectionComplianceRisk",text,"暴力催收|催收骚扰",evidence); add(signals,"mediaInvolved",text,"媒体|记者|报道",evidence); add(signals,"crossPlatformSignal",text,"全网|多平台|微博和",evidence);
        boolean rapid = latest > 30 && latest >= previous * 2; signals.put("rapidGrowth", rapid); if(rapid)evidence.add(new RuleEvidence("signal.rapidGrowth","metrics",String.valueOf(latest),"最新互动至少翻倍"));
        boolean outbreak = text.contains("二次发酵") || text.contains("再次爆发"); signals.put("secondaryOutbreak", outbreak); if(outbreak)evidence.add(new RuleEvidence("signal.secondaryOutbreak","text","二次发酵","文本信号")); return signals;
    }
    private void add(Map<String,Boolean> output,String signal,String text,String words,List<RuleEvidence> evidence){for(String word:words.split("\\|"))if(text.contains(word)){output.put(signal,true);evidence.add(new RuleEvidence("signal."+signal,"text",word,"语义关键词"));return;}output.put(signal,false);}
}
