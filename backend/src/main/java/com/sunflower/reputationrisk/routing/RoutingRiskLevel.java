package com.sunflower.reputationrisk.routing;

public enum RoutingRiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL;
    public boolean atLeast(RoutingRiskLevel other) { return ordinal() >= other.ordinal(); }
}
