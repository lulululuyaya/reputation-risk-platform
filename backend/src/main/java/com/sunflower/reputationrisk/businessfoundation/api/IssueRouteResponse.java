package com.sunflower.reputationrisk.businessfoundation.api;

import java.util.List;

public record IssueRouteResponse(
        String issueCode,
        String issueName,
        String issueDescription,
        String businessCategoryCode,
        String businessCategoryName,
        List<DepartmentRouteResponse> routes
) {
}
