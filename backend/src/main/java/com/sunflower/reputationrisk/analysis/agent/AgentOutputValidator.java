package com.sunflower.reputationrisk.analysis.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Validates provider output before it can leave the Agent boundary. */
public class AgentOutputValidator {
    private static final Set<String> EVIDENCE_TYPES = Set.of("TEXT_QUOTE", "COMMENT_SUMMARY_QUOTE");
    private static final Set<String> SOURCE_TYPES = Set.of("TITLE", "CONTENT", "COMMENT_SUMMARY");
    /** Mirrors the enabled V1 business-category contract seeded by Flyway V3. */
    private static final Set<String> BUSINESS_CATEGORY_CODES = Set.of(
            "COLLECTION_METHOD", "REPAYMENT_METHOD", "INTEREST_FEE", "CARD_ISSUANCE_REVIEW",
            "CREDIT_REVIEW", "CREDIT_REPORT_DISPUTE", "DATA_LEAK", "QUESTIONABLE_TRANSACTION",
            "ACCOUNT_SECURITY", "ACCOUNT_RESTRICTION", "TELEMARKETING", "INSURANCE_PRODUCT",
            "CARD_MARKETING", "CARD_APPLICATION_TIME", "INSTALLMENT_CARD");
    private static final List<String> FORBIDDEN_DEPARTMENTS = List.of(
            "舆情管理部", "消费者权益保护部", "品牌公关部", "卡产品运营部", "额度与授信管理部", "分期业务管理部",
            "催收管理部", "征信管理部", "客服中心", "风险管理部", "信息安全部", "法务合规部", "数字渠道部");
    private static final List<String> FORBIDDEN_WORKFLOW_TERMS = List.of(
            "工单", "sla", "处置完成", "已完成处置", "已结案", "结案", "派单", "创建任务", "完成处理");

    public AgentValidationResult validate(AnalysisAgentRequest request, AnalysisAgentResult result) {
        List<AgentValidationError> errors = new ArrayList<>();
        if (request == null) {
            errors.add(error("REQUEST_REQUIRED", "request", "analysis request is required"));
            return new AgentValidationResult(errors);
        }
        if (result == null) {
            errors.add(error("RESULT_REQUIRED", "result", "analysis result is required"));
            return new AgentValidationResult(errors);
        }

        require(result.relevant(), "relevant", errors);
        require(result.contentType(), "contentType", errors);
        require(result.sentiment(), "sentiment", errors);
        require(result.issueCodeCandidates(), "issueCodeCandidates", errors);
        require(result.semanticRiskSignals(), "semanticRiskSignals", errors);
        require(result.mediaInvolved(), "mediaInvolved", errors);
        require(result.regulatoryInvolved(), "regulatoryInvolved", errors);
        require(result.officialResponse(), "officialResponse", errors);
        require(result.manualReviewSuggested(), "manualReviewSuggested", errors);
        require(result.confidence(), "confidence", errors);
        require(result.evidence(), "evidence", errors);
        require(result.modelName(), "modelName", errors);
        require(result.modelVersion(), "modelVersion", errors);
        require(result.promptVersion(), "promptVersion", errors);
        require(result.analysisVersion(), "analysisVersion", errors);

        if (result.contentType() != null && !AgentContentType.CODES.contains(result.contentType())) {
            errors.add(error("UNKNOWN_CONTENT_TYPE", "contentType", "contentType must use a controlled V1 code"));
        }
        if (result.sentiment() != null && !AgentSentiment.CODES.contains(result.sentiment())) {
            errors.add(error("UNKNOWN_SENTIMENT", "sentiment", "sentiment must use a controlled V1 code"));
        }
        if (result.promptVersion() != null && !AnalysisAgentContract.PROMPT_VERSION.equals(result.promptVersion())) {
            errors.add(error("UNSUPPORTED_PROMPT_VERSION", "promptVersion", "promptVersion must match the V1 prompt contract"));
        }
        validateRange(result.confidence(), "confidence", errors);
        validateSignals(result.semanticRiskSignals(), errors);
        validateBusinessCategory(result, errors);
        validateIssueCandidates(result.issueCodeCandidates(), errors);

        boolean fallback = hasText(result.fallbackReason());
        if (!fallback && result.relevant() != null && result.relevant() && !hasText(result.coreAppeal())) {
            errors.add(error("CORE_APPEAL_REQUIRED", "coreAppeal", "relevant analysis must identify a core appeal"));
        }
        if (!fallback && result.evidence() != null && result.evidence().isEmpty()) {
            errors.add(error("EVIDENCE_REQUIRED", "evidence", "non-fallback analysis must include traceable evidence"));
        }
        if (fallback && result.evidence() != null && !result.evidence().isEmpty()) {
            errors.add(error("FALLBACK_EVIDENCE_FORBIDDEN", "evidence", "fallback must not fabricate evidence"));
        }

        validateEvidence(request, result.evidence(), errors);
        validateIrrelevantResult(result, errors);
        validateOfficialResponse(result, errors);
        validateForbiddenTerms(result, errors);
        return new AgentValidationResult(errors);
    }

    public AnalysisAgentResult validateOrThrow(AnalysisAgentRequest request, AnalysisAgentResult result) {
        AgentValidationResult validation = validate(request, result);
        if (!validation.isValid()) {
            throw new AgentOutputValidationException(validation.errors());
        }
        return result;
    }

    private void validateSignals(SemanticRiskSignals signals, List<AgentValidationError> errors) {
        if (signals == null) {
            return;
        }
        require(signals.consumerRightsRisk(), "semanticRiskSignals.consumerRightsRisk", errors);
        require(signals.legalRisk(), "semanticRiskSignals.legalRisk", errors);
        require(signals.regulatoryRisk(), "semanticRiskSignals.regulatoryRisk", errors);
        require(signals.dataSecurityRisk(), "semanticRiskSignals.dataSecurityRisk", errors);
        require(signals.fundSecurityRisk(), "semanticRiskSignals.fundSecurityRisk", errors);
        require(signals.suspectedFraudRisk(), "semanticRiskSignals.suspectedFraudRisk", errors);
        require(signals.misleadingMarketingRisk(), "semanticRiskSignals.misleadingMarketingRisk", errors);
        require(signals.collectionComplianceRisk(), "semanticRiskSignals.collectionComplianceRisk", errors);
        require(signals.evidenceReliability(), "semanticRiskSignals.evidenceReliability", errors);
        validateRange(signals.evidenceReliability(), "semanticRiskSignals.evidenceReliability", errors);
    }

    private void validateIssueCandidates(List<String> issueCodeCandidates, List<AgentValidationError> errors) {
        if (issueCodeCandidates == null) {
            return;
        }
        Set<String> normalized = new HashSet<>();
        for (int index = 0; index < issueCodeCandidates.size(); index++) {
            String candidate = issueCodeCandidates.get(index);
            String field = "issueCodeCandidates[" + index + "]";
            if (!hasText(candidate)) {
                errors.add(error("ISSUE_CODE_BLANK", field, "issueCode candidate must not be blank"));
            } else if (!normalized.add(candidate.trim())) {
                errors.add(error("ISSUE_CODE_DUPLICATE", field, "issueCode candidates must be unique"));
            }
        }
    }

    private void validateBusinessCategory(AnalysisAgentResult result, List<AgentValidationError> errors) {
        String candidate = result.businessCategoryCandidate();
        if (Boolean.TRUE.equals(result.relevant()) && !hasText(candidate)) {
            errors.add(error("BUSINESS_CATEGORY_REQUIRED", "businessCategoryCandidate",
                    "relevant analysis must select one controlled business category"));
            return;
        }
        if (hasText(candidate) && !BUSINESS_CATEGORY_CODES.contains(candidate.trim())) {
            errors.add(error("UNKNOWN_BUSINESS_CATEGORY", "businessCategoryCandidate",
                    "businessCategoryCandidate must use a controlled V1 code"));
        }
    }

    private void validateEvidence(AnalysisAgentRequest request, List<AgentEvidence> evidence, List<AgentValidationError> errors) {
        if (evidence == null) {
            return;
        }
        for (int index = 0; index < evidence.size(); index++) {
            AgentEvidence item = evidence.get(index);
            String field = "evidence[" + index + "]";
            if (item == null) {
                errors.add(error("EVIDENCE_REQUIRED", field, "evidence item must not be null"));
                continue;
            }
            if (!EVIDENCE_TYPES.contains(item.evidenceType())) {
                errors.add(error("UNKNOWN_EVIDENCE_TYPE", field + ".evidenceType", "unsupported evidence type"));
            }
            if (!SOURCE_TYPES.contains(item.sourceType())) {
                errors.add(error("UNKNOWN_EVIDENCE_SOURCE", field + ".sourceType", "unsupported evidence source"));
            }
            if (!hasText(item.quote())) {
                errors.add(error("EVIDENCE_QUOTE_REQUIRED", field + ".quote", "evidence quote must not be blank"));
            } else if (SOURCE_TYPES.contains(item.sourceType()) && !quoteIsTraceable(request, item)) {
                errors.add(error("EVIDENCE_NOT_TRACEABLE", field + ".quote", "evidence quote is not present in the declared input source"));
            }
            if (!hasText(item.reason())) {
                errors.add(error("EVIDENCE_REASON_REQUIRED", field + ".reason", "evidence reason must not be blank"));
            }
            if ("TEXT_QUOTE".equals(item.evidenceType()) && "COMMENT_SUMMARY".equals(item.sourceType())) {
                errors.add(error("EVIDENCE_TYPE_SOURCE_MISMATCH", field, "TEXT_QUOTE cannot use COMMENT_SUMMARY"));
            }
            if ("COMMENT_SUMMARY_QUOTE".equals(item.evidenceType()) && !"COMMENT_SUMMARY".equals(item.sourceType())) {
                errors.add(error("EVIDENCE_TYPE_SOURCE_MISMATCH", field, "COMMENT_SUMMARY_QUOTE must use COMMENT_SUMMARY"));
            }
        }
    }

    private boolean quoteIsTraceable(AnalysisAgentRequest request, AgentEvidence evidence) {
        return switch (evidence.sourceType()) {
            case "TITLE" -> request.title().contains(evidence.quote());
            case "CONTENT" -> request.content().contains(evidence.quote());
            case "COMMENT_SUMMARY" -> request.commentSummary().contains(evidence.quote());
            default -> false;
        };
    }

    private void validateIrrelevantResult(AnalysisAgentResult result, List<AgentValidationError> errors) {
        if (!Boolean.FALSE.equals(result.relevant())) {
            return;
        }
        if (hasText(result.businessCategoryCandidate()) || (result.issueCodeCandidates() != null && !result.issueCodeCandidates().isEmpty())) {
            errors.add(error("IRRELEVANT_CLASSIFICATION_FORBIDDEN", "businessCategoryCandidate", "irrelevant output must not assign business or issue candidates"));
        }
        if (hasPositiveRiskSignal(result.semanticRiskSignals())) {
            errors.add(error("IRRELEVANT_HIGH_RISK_FORBIDDEN", "semanticRiskSignals", "irrelevant output must not assert deterministic risk signals"));
        }
    }

    private void validateOfficialResponse(AnalysisAgentResult result, List<AgentValidationError> errors) {
        if (!Boolean.TRUE.equals(result.officialResponse())) {
            return;
        }
        boolean hasContentEvidence = result.evidence() != null && result.evidence().stream()
                .filter(item -> item != null)
                .anyMatch(item -> "TITLE".equals(item.sourceType()) || "CONTENT".equals(item.sourceType()));
        if (!hasContentEvidence) {
            errors.add(error("OFFICIAL_RESPONSE_EVIDENCE_REQUIRED", "officialResponse", "official response must have title or content evidence"));
        }
    }

    private void validateForbiddenTerms(AnalysisAgentResult result, List<AgentValidationError> errors) {
        List<TextField> fields = new ArrayList<>();
        fields.add(new TextField("coreAppeal", result.coreAppeal()));
        fields.add(new TextField("businessCategoryCandidate", result.businessCategoryCandidate()));
        fields.add(new TextField("fallbackReason", result.fallbackReason()));
        if (result.issueCodeCandidates() != null) {
            for (int index = 0; index < result.issueCodeCandidates().size(); index++) {
                fields.add(new TextField("issueCodeCandidates[" + index + "]", result.issueCodeCandidates().get(index)));
            }
        }
        if (result.evidence() != null) {
            for (int index = 0; index < result.evidence().size(); index++) {
                AgentEvidence item = result.evidence().get(index);
                if (item != null) {
                    fields.add(new TextField("evidence[" + index + "].quote", item.quote()));
                    fields.add(new TextField("evidence[" + index + "].reason", item.reason()));
                }
            }
        }
        for (TextField field : fields) {
            if (!hasText(field.value())) {
                continue;
            }
            for (String department : FORBIDDEN_DEPARTMENTS) {
                if (field.value().contains(department)) {
                    errors.add(error("DEPARTMENT_OUTPUT_FORBIDDEN", field.name(), "analysis output must not name a department"));
                }
            }
            String lowercase = field.value().toLowerCase(Locale.ROOT);
            for (String forbidden : FORBIDDEN_WORKFLOW_TERMS) {
                if (lowercase.contains(forbidden)) {
                    errors.add(error("WORKFLOW_OUTPUT_FORBIDDEN", field.name(), "analysis output must not decide workflow, SLA, or completion"));
                }
            }
        }
    }

    private boolean hasPositiveRiskSignal(SemanticRiskSignals signals) {
        return signals != null && (Boolean.TRUE.equals(signals.consumerRightsRisk())
                || Boolean.TRUE.equals(signals.legalRisk()) || Boolean.TRUE.equals(signals.regulatoryRisk())
                || Boolean.TRUE.equals(signals.dataSecurityRisk()) || Boolean.TRUE.equals(signals.fundSecurityRisk())
                || Boolean.TRUE.equals(signals.suspectedFraudRisk()) || Boolean.TRUE.equals(signals.misleadingMarketingRisk())
                || Boolean.TRUE.equals(signals.collectionComplianceRisk()));
    }

    private void validateRange(Double value, String field, List<AgentValidationError> errors) {
        if (value != null && (value.isNaN() || value.isInfinite() || value < 0.0d || value > 1.0d)) {
            errors.add(error("VALUE_OUT_OF_RANGE", field, field + " must be between 0 and 1"));
        }
    }

    private void require(Object value, String field, List<AgentValidationError> errors) {
        if (value == null || (value instanceof String string && !hasText(string))) {
            errors.add(error("REQUIRED_FIELD_MISSING", field, field + " is required"));
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private AgentValidationError error(String code, String field, String message) {
        return new AgentValidationError(code, field, message);
    }

    private record TextField(String name, String value) {
    }
}
