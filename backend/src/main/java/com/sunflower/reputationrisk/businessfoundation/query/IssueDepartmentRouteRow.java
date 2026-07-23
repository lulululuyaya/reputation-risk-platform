package com.sunflower.reputationrisk.businessfoundation.query;

public record IssueDepartmentRouteRow(
        String businessCategoryCode,
        String businessCategoryName,
        String unitCode,
        String unitName,
        String unitType,
        String mappingRole,
        String conditionCode,
        String conditionParams
) {
}
