package com.sunflower.reputationrisk.businessfoundation.api;

public record DepartmentRouteResponse(
        String unitCode,
        String unitName,
        String unitType,
        String mappingRole,
        RoutingConditionResponse condition
) {
}
