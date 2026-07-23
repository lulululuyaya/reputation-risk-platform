package com.sunflower.reputationrisk.multiagent;

import java.util.*;

public final class MultiAgentOutputValidator {
    private static final Set<String> SENTIMENT=Set.of("POSITIVE","NEUTRAL","NEGATIVE","MIXED"),STANCE=Set.of("SUPPORT","NEUTRAL","QUESTION","OPPOSE","UNKNOWN"),RISK=Set.of("LOW","MEDIUM","HIGH","CRITICAL");
    private MultiAgentOutputValidator(){}
    public static List<String> validateStructure(String key,Map<String,Object> output){return MultiAgentSchemaValidator.validate(key,output);}
    @SuppressWarnings("unchecked") public static List<String> validate(String key,Map<String,Object> output,Map<String,Object> context){List<String> errors=new ArrayList<>(validateStructure(key,output)); if(output==null)return errors; if(!(output.get("confidence") instanceof Number))errors.add("MISSING_CONFIDENCE"); else {double confidence=((Number)output.get("confidence")).doubleValue(); if(confidence<0d||confidence>1d)errors.add("INVALID_CONFIDENCE_RANGE");} if("emotion-analysis-agent-v1".equals(key)){if(!SENTIMENT.contains(String.valueOf(output.get("overallSentiment"))))errors.add("INVALID_SENTIMENT");if(!STANCE.contains(String.valueOf(output.get("stance"))))errors.add("INVALID_STANCE");} if("appeal-extraction-agent-v1".equals(key)){Object issue=output.get("issueCode");if(issue!=null&&!((Set<String>)context.getOrDefault("enabledIssueCodes",Set.of())).contains(String.valueOf(issue)))errors.add("UNKNOWN_ISSUE_CODE");}if("risk-identification-agent-v1".equals(key)){if(!RISK.contains(String.valueOf(output.get("semanticCurrentRiskLevel"))))errors.add("INVALID_CURRENT_RISK");if(!RISK.contains(String.valueOf(output.get("semanticPotentialRiskLevel"))))errors.add("INVALID_POTENTIAL_RISK");}return errors;}
}
