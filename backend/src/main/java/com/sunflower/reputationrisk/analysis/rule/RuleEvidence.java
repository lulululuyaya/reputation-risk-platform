package com.sunflower.reputationrisk.analysis.rule;

public record RuleEvidence(String rule, String field, String matchedText, String reason) { }
