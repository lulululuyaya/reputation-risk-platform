package com.sunflower.reputationrisk.routing;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

/** Canonical, sorted business input snapshot; excludes wall clock and database identities. */
public final class RoutingInputFingerprintCalculator {
    private final ObjectMapper json = new ObjectMapper();
    public String calculate(EventRoutingInput input, String ruleVersion) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonicalJson(input, ruleVersion).getBytes(StandardCharsets.UTF_8))); }
        catch (Exception exception) { throw new IllegalStateException("cannot calculate routing input fingerprint", exception); }
    }
    public String canonicalJson(EventRoutingInput input, String ruleVersion) {
        try { Map<String,Object> root=new TreeMap<>(); root.put("analysisFallback",input.analysisFallback()); root.put("confidence",input.confidence()==null?null:input.confidence().stripTrailingZeros().toPlainString()); root.put("crossPlatform",input.crossPlatform()); root.put("currentRiskLevel",input.currentRiskLevel()==null?null:input.currentRiskLevel().name()); root.put("eventCode",input.eventCode()); root.put("issueCode",input.issueCode()); root.put("kolInvolved",input.kolInvolved()); root.put("mediaInvolved",input.mediaInvolved()); root.put("potentialRiskLevel",input.potentialRiskLevel()==null?null:input.potentialRiskLevel().name()); root.put("routingRuleVersion",ruleVersion); root.put("sensitiveTags",input.sensitiveTags().stream().sorted().toList()); return json.writeValueAsString(root); }
        catch (Exception exception) { throw new IllegalStateException("cannot serialize routing input", exception); }
    }
}
