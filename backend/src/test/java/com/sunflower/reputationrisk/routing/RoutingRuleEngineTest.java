package com.sunflower.reputationrisk.routing;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class RoutingRuleEngineTest {
    private final RoutingRuleEngine engine = new RoutingRuleEngine();

    @Test void routesSinglePrimaryAndKeepsFingerprintStable() {
        EventRoutingResult first=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false), config(primary("P1","ISSUE_A","OU-A")));
        EventRoutingResult second=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false), config(primary("P1","ISSUE_A","OU-A")));
        assertThat(first.primaryDepartment()).isEqualTo("OU-A"); assertThat(first.manualReviewRequired()).isFalse(); assertThat(first.inputFingerprint()).isEqualTo(second.inputFingerprint());
    }
    @Test void addsFixedAssistAndDeduplicatesDepartments() {
        EventRoutingResult result=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(primary("P1","ISSUE_A","OU-A"),map("A1","ISSUE_A","OU-B",RouteRole.ASSIST,"",Map.of(),20,true,true),map("A2","ISSUE_A","OU-B",RouteRole.ASSIST,"",Map.of(),30,true,true)));
        assertThat(result.assistDepartments()).containsExactly("OU-B");
    }
    @Test void sensitiveTagTriggersConfiguredAssist() {
        RoutingConfiguration.EscalationRule rule=rule("R1","SENSITIVE_TAG_ANY",Map.of("tags","DATA_SECURITY,LEGAL"),"ADD_ASSIST","OU-INFOSEC",10);
        EventRoutingResult result=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false,"DATA_SECURITY"),config(List.of(primary("P1","ISSUE_A","OU-A")),List.of(rule)));
        assertThat(result.assistDepartments()).containsExactly("OU-INFOSEC"); assertThat(result.matchedRuleIds()).contains("R1");
    }
    @Test void highOrCriticalAlwaysRequiresManualReview() { assertThat(engine.route(input("ISSUE_A",RoutingRiskLevel.HIGH,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(primary("P1","ISSUE_A","OU-A"))).manualReviewRequired()).isTrue(); }
    @Test void crossPlatformAndMediaRulesEscalateOnlyConfiguredDepartments() {
        RoutingConfiguration.EscalationRule cross=rule("R1","CROSS_PLATFORM",Map.of(),"ADD_ASSIST","OU-OPINION",20); RoutingConfiguration.EscalationRule media=rule("R2","MEDIA_INVOLVED",Map.of(),"ADD_CONDITIONAL","OU-PR",10);
        EventRoutingInput value=new EventRoutingInput("EVT-1","ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,java.util.Set.of(),true,true,false,BigDecimal.ONE,false);
        EventRoutingResult result=engine.route(value,config(List.of(primary("P1","ISSUE_A","OU-A")),List.of(cross,media)));
        assertThat(result.assistDepartments()).containsExactly("OU-OPINION"); assertThat(result.conditionalDepartments()).containsExactly("OU-PR");
    }
    @Test void kolRuleEscalatesOnlyItsConfiguredDepartment() {
        RoutingConfiguration.EscalationRule kol=rule("R1","KOL_INVOLVED",Map.of(),"ADD_ASSIST","OU-PR",10);
        EventRoutingInput value=new EventRoutingInput("EVT-1","ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,java.util.Set.of(),false,false,true,BigDecimal.ONE,false);
        assertThat(engine.route(value,config(List.of(primary("P1","ISSUE_A","OU-A")),List.of(kol))).assistDepartments()).containsExactly("OU-PR");
    }
    @Test void unknownIssueRequiresManualReviewWithoutDepartment() { EventRoutingResult result=engine.route(input("UNKNOWN",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(primary("P1","ISSUE_A","OU-A"))); assertThat(result.primaryDepartment()).isNull(); assertThat(result.manualReviewRequired()).isTrue(); }
    @Test void disabledDepartmentAndMappingCannotEnterResult() { EventRoutingResult result=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(map("P1","ISSUE_A","OU-A",RouteRole.PRIMARY,"",Map.of(),10,false,true),map("P2","ISSUE_A","OU-B",RouteRole.PRIMARY,"",Map.of(),10,true,false))); assertThat(result.primaryDepartment()).isNull(); assertThat(result.manualReviewRequired()).isTrue(); }
    @Test void conflictingPrimariesRequireManualReview() { EventRoutingResult result=engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(primary("P1","ISSUE_A","OU-A"),primary("P2","ISSUE_A","OU-B"))); assertThat(result.primaryDepartment()).isNull(); assertThat(result.routeReasons()).extracting(RouteReason::code).contains("PRIMARY_DEPARTMENT_CONFLICT"); }
    @Test void lowConfidenceAndFallbackRequireManualReview() { assertThat(engine.route(input("ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,new BigDecimal("0.69"),true),config(primary("P1","ISSUE_A","OU-A"))).routeReasons()).extracting(RouteReason::code).contains("LOW_CONFIDENCE_REVIEW","ANALYSIS_FALLBACK_REVIEW"); }
    @Test void conditionalMappingUsesConfiguredRiskThreshold() { EventRoutingResult result=engine.route(input("ISSUE_A",RoutingRiskLevel.HIGH,RoutingRiskLevel.LOW,BigDecimal.ONE,false),config(primary("P1","ISSUE_A","OU-A"),map("C1","ISSUE_A","OU-C",RouteRole.CONDITIONAL,"CURRENT_RISK_AT_LEAST",Map.of("minimumRiskLevel","HIGH"),10,true,true))); assertThat(result.conditionalDepartments()).containsExactly("OU-C"); }
    @Test void rulePriorityProducesStableMatchedRuleOrder() { RoutingConfiguration.EscalationRule later=rule("R2","MEDIA_INVOLVED",Map.of(),"ADD_ASSIST","OU-B",20); RoutingConfiguration.EscalationRule first=rule("R1","MEDIA_INVOLVED",Map.of(),"ADD_ASSIST","OU-C",10); EventRoutingInput value=new EventRoutingInput("EVT-1","ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,java.util.Set.of(),false,true,false,BigDecimal.ONE,false); assertThat(engine.route(value,config(List.of(primary("P1","ISSUE_A","OU-A")),List.of(later,first))).matchedRuleIds()).containsSubsequence("R1","R2"); }
    @Test void unknownOrDisabledEscalationDepartmentCannotEnterResult() { RoutingConfiguration.EscalationRule disabled= new RoutingConfiguration.EscalationRule("R1","R","MEDIA_INVOLVED",Map.of(),"ADD_ASSIST","OU-X",1,true,false); EventRoutingInput value=new EventRoutingInput("EVT-1","ISSUE_A",RoutingRiskLevel.LOW,RoutingRiskLevel.LOW,java.util.Set.of(),false,true,false,BigDecimal.ONE,false); assertThat(engine.route(value,config(List.of(primary("P1","ISSUE_A","OU-A")),List.of(disabled))).assistDepartments()).isEmpty(); }

    private EventRoutingInput input(String issue,RoutingRiskLevel current,RoutingRiskLevel potential,BigDecimal confidence,boolean fallback,String... tags){return new EventRoutingInput("EVT-1",issue,current,potential,java.util.Set.of(tags),false,false,false,confidence,fallback);}
    private RoutingConfiguration config(RoutingConfiguration.DepartmentMapping... rows){return config(List.of(rows),List.of());}
    private RoutingConfiguration config(List<RoutingConfiguration.DepartmentMapping> rows,List<RoutingConfiguration.EscalationRule> rules){return new RoutingConfiguration("routing-v1",rows,rules);}
    private RoutingConfiguration.DepartmentMapping primary(String id,String issue,String department){return map(id,issue,department,RouteRole.PRIMARY,"",Map.of(),10,true,true);}
    private RoutingConfiguration.DepartmentMapping map(String id,String issue,String department,RouteRole role,String condition,Map<String,String> params,int priority,boolean enabled,boolean departmentEnabled){return new RoutingConfiguration.DepartmentMapping(id,issue,department,role,condition,params,priority,enabled,departmentEnabled);}
    private RoutingConfiguration.EscalationRule rule(String id,String condition,Map<String,String> params,String action,String department,int priority){return new RoutingConfiguration.EscalationRule(id,id,condition,params,action,department,priority,true,true);}
}
