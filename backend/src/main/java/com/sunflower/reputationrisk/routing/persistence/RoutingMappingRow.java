package com.sunflower.reputationrisk.routing.persistence;

public record RoutingMappingRow(String publicId, String issueCode, String departmentCode, String relationType,
                                String conditionCode, String conditionParams, Integer priority,
                                Boolean mappingEnabled, Boolean departmentEnabled) { }
