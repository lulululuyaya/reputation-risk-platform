package com.sunflower.reputationrisk.routing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Deterministic M5-A rule engine.  Departments can only enter from enabled configuration rows. */
public final class RoutingRuleEngine {
    public static final BigDecimal DEFAULT_MINIMUM_CONFIDENCE = new BigDecimal("0.70");
    private final RoutingInputFingerprintCalculator fingerprints;
    public RoutingRuleEngine() { this(new RoutingInputFingerprintCalculator()); }
    public RoutingRuleEngine(RoutingInputFingerprintCalculator fingerprints) { this.fingerprints=fingerprints; }

    public EventRoutingResult route(EventRoutingInput input, RoutingConfiguration configuration) {
        List<RouteReason> reasons=new ArrayList<>(); LinkedHashSet<String> matched=new LinkedHashSet<>();
        List<RoutingConfiguration.DepartmentMapping> rows=configuration.mappings().stream()
                .filter(row->eligible(row,input)).sorted(Comparator.comparingInt(RoutingConfiguration.DepartmentMapping::priority).thenComparing(RoutingConfiguration.DepartmentMapping::publicId)).toList();
        List<RoutingConfiguration.DepartmentMapping> primaryRows=rows.stream().filter(row->row.role()==RouteRole.PRIMARY).toList();
        String primary=null; boolean manual=false;
        if (input.issueCode()==null || input.issueCode().isBlank()) { manual=true; reasons.add(reason("ISSUE_CODE_MISSING",null,"上游未提供标准 issueCode")); }
        else if (primaryRows.isEmpty()) { manual=true; reasons.add(reason("ISSUE_MAPPING_NOT_FOUND",null,"未找到启用的主责映射")); }
        else if (primaryRows.stream().map(RoutingConfiguration.DepartmentMapping::departmentCode).distinct().count()!=1) { manual=true; reasons.add(reason("PRIMARY_DEPARTMENT_CONFLICT",null,"多个启用主责部门")); }
        else { RoutingConfiguration.DepartmentMapping row=primaryRows.getFirst(); primary=row.departmentCode(); matched.add(row.publicId()); reasons.add(reason("PRIMARY_MAPPING",row.publicId(),row.departmentCode())); }
        LinkedHashSet<String> assists=new LinkedHashSet<>(), conditionals=new LinkedHashSet<>();
        for (RoutingConfiguration.DepartmentMapping row:rows) { if(row.role()==RouteRole.ASSIST){assists.add(row.departmentCode());matched.add(row.publicId());reasons.add(reason("ASSIST_MAPPING",row.publicId(),row.departmentCode()));} if(row.role()==RouteRole.CONDITIONAL){conditionals.add(row.departmentCode());matched.add(row.publicId());reasons.add(reason("CONDITIONAL_MAPPING",row.publicId(),row.departmentCode()));} }
        for (RoutingConfiguration.EscalationRule rule:configuration.escalationRules().stream().filter(rule->eligible(rule,input)).sorted(Comparator.comparingInt(RoutingConfiguration.EscalationRule::priority).thenComparing(RoutingConfiguration.EscalationRule::publicId)).toList()) {
            matched.add(rule.publicId()); reasons.add(reason("ESCALATION_"+rule.actionCode(),rule.publicId(),rule.ruleCode()));
            switch(rule.actionCode()) { case "ADD_ASSIST" -> assists.add(rule.targetDepartmentCode()); case "ADD_CONDITIONAL" -> conditionals.add(rule.targetDepartmentCode()); case "REQUIRE_MANUAL_REVIEW" -> manual=true; default -> throw new IllegalStateException("unsupported routing action"); }
        }
        if (high(input.currentRiskLevel()) || high(input.potentialRiskLevel())) { manual=true; reasons.add(reason("RISK_LEVEL_REVIEW",null,"HIGH 或 CRITICAL 风险")); }
        if (input.analysisFallback()) { manual=true; reasons.add(reason("ANALYSIS_FALLBACK_REVIEW",null,"分析使用安全降级")); }
        if (input.confidence()==null || input.confidence().compareTo(DEFAULT_MINIMUM_CONFIDENCE)<0) { manual=true; reasons.add(reason("LOW_CONFIDENCE_REVIEW",null,"置信度低于 "+DEFAULT_MINIMUM_CONFIDENCE)); }
        assists.remove(primary); conditionals.remove(primary); conditionals.removeAll(assists);
        return new EventRoutingResult(primary,List.copyOf(assists),List.copyOf(conditionals),List.copyOf(matched),List.copyOf(reasons),manual,configuration.version(),fingerprints.calculate(input,configuration.version()));
    }

    private boolean eligible(RoutingConfiguration.DepartmentMapping row,EventRoutingInput input) { return row.enabled()&&row.departmentEnabled()&&sameIssue(row.issueCode(),input.issueCode())&&conditionMatches(row.conditionCode(),row.conditionParams(),input); }
    private boolean eligible(RoutingConfiguration.EscalationRule rule,EventRoutingInput input) { return rule.enabled()&&(rule.targetDepartmentCode()==null||rule.departmentEnabled())&&conditionMatches(rule.conditionType(),rule.conditionParams(),input); }
    private boolean sameIssue(String left,String right){return left!=null&&left.equals(right);}
    private boolean conditionMatches(String condition,java.util.Map<String,String> params,EventRoutingInput input) { if(condition==null||condition.isBlank()||"ALWAYS".equals(condition))return true; return switch(condition){ case "CURRENT_RISK_AT_LEAST" -> atLeast(input.currentRiskLevel(),params.get("minimumRiskLevel")); case "POTENTIAL_RISK_AT_LEAST" -> atLeast(input.potentialRiskLevel(),params.get("minimumRiskLevel")); case "SENSITIVE_TAG_ANY" -> input.sensitiveTags().stream().map(value->value.toUpperCase(Locale.ROOT)).anyMatch(value->Set.of(params.getOrDefault("tags","").split(",")).contains(value)); case "CROSS_PLATFORM", "CROSS_PLATFORM_SPREAD" -> input.crossPlatform(); case "MEDIA_INVOLVED" -> input.mediaInvolved(); case "KOL_INVOLVED" -> input.kolInvolved(); default -> false; }; }
    private boolean atLeast(RoutingRiskLevel value,String threshold){if(value==null||threshold==null)return false;try{return value.atLeast(RoutingRiskLevel.valueOf(threshold));}catch(IllegalArgumentException ignored){return false;}}
    private boolean high(RoutingRiskLevel value){return value==RoutingRiskLevel.HIGH||value==RoutingRiskLevel.CRITICAL;}
    private RouteReason reason(String code,String rule,String detail){return new RouteReason(code,rule,detail);}
}
