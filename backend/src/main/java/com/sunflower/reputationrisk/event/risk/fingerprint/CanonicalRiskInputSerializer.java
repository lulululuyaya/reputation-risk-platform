package com.sunflower.reputationrisk.event.risk.fingerprint;

import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.*;
import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Stable Canonical JSON for business inputs only; no runtime ids or wall-clock fields are accepted. */
public final class CanonicalRiskInputSerializer {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS");
    private final ObjectMapper json = new ObjectMapper();
    private final EventRiskScoringPolicy policy;
    public CanonicalRiskInputSerializer() { this(EventRiskScoringPolicy.eventRiskRuleV1()); }
    public CanonicalRiskInputSerializer(EventRiskScoringPolicy policy) { this.policy = policy; }
    public String serialize(EventRiskAssessmentInput input) {
        try { return json.writeValueAsString(snapshot(input)); }
        catch (Exception exception) { throw new IllegalStateException("cannot serialize canonical event-risk input", exception); }
    }
    public Map<String, Object> snapshot(EventRiskAssessmentInput input) {
        Map<String, Object> root = new TreeMap<>();
        root.put("assessmentKey", input.assessmentKey()); root.put("assessmentTime", time(input.assessmentTime()));
        root.put("aggregationFingerprint", input.aggregationFingerprint()); root.put("aggregationKey", input.aggregationKey()); root.put("eventId", input.eventId()); root.put("ruleVersion", input.ruleVersion());
        List<PrimaryContentMember> members = input.primaryMembers().stream().filter(value -> !value.publishedAt().isAfter(input.assessmentTime()) && !value.recordedAt().isAfter(input.assessmentTime())).sorted(Comparator.comparingLong(PrimaryContentMember::contentId).thenComparingLong(PrimaryContentMember::relationId)).toList();
        Set<Long> memberIds = members.stream().map(PrimaryContentMember::contentId).collect(java.util.stream.Collectors.toSet());
        root.put("members", members.stream().map(value -> member(value, input.assessmentTime())).toList());
        root.put("analyses", input.analysisCandidates().stream().filter(value -> memberIds.contains(value.contentId()) && !value.analyzedAt().isAfter(input.assessmentTime())).sorted(Comparator.comparingLong(ContentAnalysisCandidate::contentId).thenComparing(ContentAnalysisCandidate::analysisKey).thenComparing(ContentAnalysisCandidate::analyzedAt).thenComparingLong(ContentAnalysisCandidate::analysisId)).map(this::analysis).toList());
        root.put("metricSnapshots", input.metricSnapshots().stream().filter(value -> memberIds.contains(value.contentId()) && !value.snapshotAt().isAfter(input.assessmentTime())).sorted(Comparator.comparingLong(MetricSnapshotInput::contentId).thenComparing(MetricSnapshotInput::snapshotAt).thenComparingLong(MetricSnapshotInput::snapshotId)).map(this::metric).toList());
        root.put("propagationRelations", input.propagationRelations().stream().filter(value -> !value.relatedAt().isAfter(input.assessmentTime()) && (memberIds.contains(value.sourceContentId()) || memberIds.contains(value.targetContentId()))).sorted(Comparator.comparingLong(PropagationRelationInput::relationId)).map(this::propagation).toList());
        root.put("propagationSourceObserved", input.propagationSourceObserved());
        Map<String,Object> policySnapshot = new TreeMap<>(); policySnapshot.put("currentWeights", new TreeMap<>(policy.currentWeights())); policySnapshot.put("potentialWeights", new TreeMap<>(policy.potentialWeights())); policySnapshot.put("observationWindowHours", policy.observationWindow().toHours()); policySnapshot.put("slowRiseThreshold", number(policy.slowRiseThreshold())); policySnapshot.put("rapidRiseThreshold", number(policy.rapidRiseThreshold())); policySnapshot.put("decliningThreshold", number(policy.decliningThreshold())); policySnapshot.put("completenessCap", number(policy.completenessCap())); root.put("scoringPolicy", policySnapshot);
        return root;
    }
    private Map<String,Object> member(PrimaryContentMember value, java.time.LocalDateTime assessmentTime) { Map<String,Object> map = new TreeMap<>(); map.put("contentId",value.contentId());map.put("platformCode",value.platformCode());map.put("publishedAt",time(value.publishedAt()));map.put("recordedAt",time(value.recordedAt()));map.put("relationId",value.relationId());map.put("publisher",value.publisher()==null||value.publisher().recordedAt().isAfter(assessmentTime)?null:publisher(value.publisher()));return map; }
    private Map<String,Object> publisher(PublisherInput value) { Map<String,Object> map=new TreeMap<>();map.put("followerCount",value.followerCount());map.put("publisherId",value.publisherId());map.put("publisherTypeCode",value.publisherTypeCode());map.put("recordedAt",time(value.recordedAt()));map.put("verified",value.verified());return map; }
    private Map<String,Object> analysis(ContentAnalysisCandidate value) { Map<String,Object> map=new TreeMap<>();map.put("analysisId",value.analysisId());map.put("analysisKey",value.analysisKey());map.put("analysisStatus",value.analysisStatus());map.put("analyzedAt",time(value.analyzedAt()));map.put("confidence",number(value.confidence()));map.put("contentId",value.contentId());map.put("currentRiskLevel",value.currentRiskLevel());map.put("currentRiskScore",number(value.currentRiskScore()));map.put("hasTraceableEvidence",value.hasTraceableEvidence());map.put("mediaInvolved",value.mediaInvolved());map.put("resultJsonSha256",value.resultJsonSha256());map.put("riskTypeCodes",value.riskTypeCodes().stream().filter(Objects::nonNull).sorted().toList());map.put("sentimentCode",value.sentimentCode());return map; }
    private Map<String,Object> metric(MetricSnapshotInput value) { Map<String,Object> map=new TreeMap<>();map.put("commentCount",value.commentCount());map.put("contentId",value.contentId());map.put("favoriteCount",value.favoriteCount());map.put("likeCount",value.likeCount());map.put("repostCount",value.repostCount());map.put("shareCount",value.shareCount());map.put("snapshotAt",time(value.snapshotAt()));map.put("snapshotId",value.snapshotId());return map; }
    private Map<String,Object> propagation(PropagationRelationInput value) { Map<String,Object> map=new TreeMap<>();map.put("relationId",value.relationId());map.put("relationTypeCode",value.relationTypeCode());map.put("relatedAt",time(value.relatedAt()));map.put("sourceContentId",value.sourceContentId());map.put("targetContentId",value.targetContentId());return map; }
    private String number(BigDecimal value) { return value == null ? null : value.stripTrailingZeros().toPlainString(); }
    private String time(java.time.LocalDateTime value) { return value == null ? null : TIME.format(value); }
}
