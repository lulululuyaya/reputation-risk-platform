package com.sunflower.reputationrisk.event.risk.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** All time-bounded inputs required by the pure M4-B2 engine. */
public record EventRiskAssessmentInput(
        long eventId, LocalDateTime assessmentTime, String assessmentKey, String ruleVersion,
        String aggregationKey, String aggregationFingerprint, List<PrimaryContentMember> primaryMembers,
        List<ContentAnalysisCandidate> analysisCandidates, List<MetricSnapshotInput> metricSnapshots,
        List<PropagationRelationInput> propagationRelations, boolean propagationSourceObserved
) {
    public EventRiskAssessmentInput {
        if (eventId < 1 || assessmentTime == null || blank(assessmentKey) || blank(ruleVersion)) throw new IllegalArgumentException("event identity and assessment time are required");
        primaryMembers = List.copyOf(primaryMembers == null ? List.of() : primaryMembers);
        analysisCandidates = List.copyOf(analysisCandidates == null ? List.of() : analysisCandidates);
        metricSnapshots = List.copyOf(metricSnapshots == null ? List.of() : metricSnapshots);
        propagationRelations = List.copyOf(propagationRelations == null ? List.of() : propagationRelations);
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }

    public record PrimaryContentMember(long relationId, long contentId, String platformCode, LocalDateTime publishedAt,
                                       LocalDateTime recordedAt, PublisherInput publisher) {
        public PrimaryContentMember { if (relationId < 1 || contentId < 1 || blank(platformCode) || publishedAt == null || recordedAt == null) throw new IllegalArgumentException("complete PRIMARY_CONTENT member is required"); }
    }
    public record PublisherInput(long publisherId, Long followerCount, String publisherTypeCode, boolean verified, LocalDateTime recordedAt) {
        public PublisherInput { if (publisherId < 1 || recordedAt == null) throw new IllegalArgumentException("publisher id and record time are required"); }
    }
    public record ContentAnalysisCandidate(long analysisId, long contentId, String analysisKey, String analysisStatus,
                                           LocalDateTime analyzedAt, BigDecimal currentRiskScore, String currentRiskLevel,
                                           BigDecimal confidence, Set<String> riskTypeCodes, String sentimentCode,
                                           boolean hasTraceableEvidence, Boolean mediaInvolved, String resultJsonSha256) {
        public ContentAnalysisCandidate {
            if (analysisId < 1 || contentId < 1 || blank(analysisKey) || blank(analysisStatus) || analyzedAt == null) throw new IllegalArgumentException("complete analysis audit identity is required");
            riskTypeCodes = Set.copyOf(riskTypeCodes == null ? Set.of() : riskTypeCodes);
        }
    }
    public record MetricSnapshotInput(long snapshotId, long contentId, LocalDateTime snapshotAt, long likeCount,
                                      long favoriteCount, long commentCount, long repostCount, long shareCount) {
        public MetricSnapshotInput { if (snapshotId < 1 || contentId < 1 || snapshotAt == null) throw new IllegalArgumentException("metric snapshot identity is required"); }
        public long engagement() { return safeAdd(safeAdd(safeAdd(likeCount, favoriteCount), commentCount), safeAdd(repostCount, shareCount)); }
        private long safeAdd(long left, long right) { return left < 0 || right < 0 || Long.MAX_VALUE - left < right ? -1 : left + right; }
    }
    public record PropagationRelationInput(long relationId, long sourceContentId, long targetContentId, String relationTypeCode, LocalDateTime relatedAt) {
        public PropagationRelationInput { if (relationId < 1 || sourceContentId < 1 || targetContentId < 1 || blank(relationTypeCode) || relatedAt == null) throw new IllegalArgumentException("propagation relation identity is required"); }
    }
}
