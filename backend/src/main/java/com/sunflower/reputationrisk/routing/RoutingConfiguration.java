package com.sunflower.reputationrisk.routing;

import java.util.List;
import java.util.Map;

/** Immutable database configuration snapshot consumed by the pure routing engine. */
public record RoutingConfiguration(String version, List<DepartmentMapping> mappings, List<EscalationRule> escalationRules) {
    public RoutingConfiguration {
        mappings = List.copyOf(mappings == null ? List.of() : mappings);
        escalationRules = List.copyOf(escalationRules == null ? List.of() : escalationRules);
    }
    public record DepartmentMapping(String publicId, String issueCode, String departmentCode, RouteRole role,
                                    String conditionCode, Map<String,String> conditionParams, int priority,
                                    boolean enabled, boolean departmentEnabled) {
        public DepartmentMapping { conditionParams = Map.copyOf(conditionParams == null ? Map.of() : conditionParams); }
    }
    public record EscalationRule(String publicId, String ruleCode, String conditionType, Map<String,String> conditionParams,
                                 String actionCode, String targetDepartmentCode, int priority, boolean enabled,
                                 boolean departmentEnabled) {
        public EscalationRule { conditionParams = Map.copyOf(conditionParams == null ? Map.of() : conditionParams); }
    }
}
