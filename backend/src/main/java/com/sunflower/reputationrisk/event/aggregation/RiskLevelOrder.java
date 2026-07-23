package com.sunflower.reputationrisk.event.aggregation;

import java.util.List;

final class RiskLevelOrder {
    private static final List<String> ORDER = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private RiskLevelOrder() { }
    static int rank(String level) { int index = ORDER.indexOf(level); return index < 0 ? -1 : index; }
    static String max(String left, String right) { return rank(left) >= rank(right) ? left : right; }
}
