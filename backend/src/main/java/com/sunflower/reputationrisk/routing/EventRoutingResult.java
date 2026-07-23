package com.sunflower.reputationrisk.routing;

import java.util.List;

public record EventRoutingResult(
        String primaryDepartment, List<String> assistDepartments, List<String> conditionalDepartments,
        List<String> matchedRuleIds, List<RouteReason> routeReasons, boolean manualReviewRequired,
        String routingRuleVersion, String inputFingerprint
) {
    public EventRoutingResult { assistDepartments=List.copyOf(assistDepartments); conditionalDepartments=List.copyOf(conditionalDepartments); matchedRuleIds=List.copyOf(matchedRuleIds); routeReasons=List.copyOf(routeReasons); }
}
