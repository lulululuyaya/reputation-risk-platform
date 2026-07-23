package com.sunflower.reputationrisk.routing.persistence;

public record EscalationRuleRow(String publicId, String ruleCode, String conditionType, String conditionParams,
                                String actionCode, String departmentCode, Integer priority,
                                Boolean enabled, Boolean departmentEnabled) { }
