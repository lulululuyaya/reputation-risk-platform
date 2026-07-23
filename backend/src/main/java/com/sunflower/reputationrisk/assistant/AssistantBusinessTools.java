package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.AssistantTool;
import com.sunflower.reputationrisk.assistant.api.AssistantToolData;
import com.sunflower.reputationrisk.assistant.api.AssistantToolResult;
import com.sunflower.reputationrisk.demo.workflow.DemoWorkflowService;
import com.sunflower.reputationrisk.event.api.EventDetailResponse;
import com.sunflower.reputationrisk.event.api.EventNotFoundException;
import com.sunflower.reputationrisk.event.query.EventQueryService;
import com.sunflower.reputationrisk.event.risk.api.EventRiskAssessmentResponse;
import com.sunflower.reputationrisk.event.risk.api.RiskEvidenceResponse;
import com.sunflower.reputationrisk.event.risk.api.RiskFactorContributionResponse;
import com.sunflower.reputationrisk.event.risk.query.EventPublicId;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentNotFoundException;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The only assistant-to-business integration point. It invokes existing application
 * services exclusively; there is no Mapper, repository, SQL, or state mutation here.
 */
@Service
@Profile({"local", "mock-local"})
public class AssistantBusinessTools {
    private static final Logger LOGGER = LoggerFactory.getLogger(AssistantBusinessTools.class);
    private final EventQueryService eventQueryService;
    private final EventRiskAssessmentQueryService riskQueryService;
    private final DemoWorkflowService workflowService;

    public AssistantBusinessTools(EventQueryService eventQueryService,
                                  EventRiskAssessmentQueryService riskQueryService,
                                  DemoWorkflowService workflowService) {
        this.eventQueryService = eventQueryService;
        this.riskQueryService = riskQueryService;
        this.workflowService = workflowService;
    }

    public AssistantToolResult<AssistantToolData.EventContext> getEventContext(String eventPublicId) {
        return invoke(AssistantTool.GET_EVENT_CONTEXT, eventPublicId, () -> {
            EventDetailResponse event = eventQueryService.get(eventPublicId);
            List<String> warnings = new ArrayList<>();
            if (blank(event.issueCode())) warnings.add("issueCode 缺失。");
            if (event.primaryDepartment() == null) warnings.add("主责部门尚未确定。");
            if (event.memberContentStats() == null) warnings.add("成员内容统计缺失。");
            Boolean manualReviewRequired = "REVIEW".equals(event.status()) ? Boolean.TRUE : null;
            if (manualReviewRequired == null) warnings.add("当前事件数据没有独立的人工复核需求判定字段。");
            return new AssistantToolData.EventContext(event.eventId(), event.title(), event.summary(), event.status(),
                    event.businessCategoryCode(), event.businessCategoryName(), event.issueCode(), event.currentRiskLevel(),
                    event.potentialRiskLevel(), department(event.primaryDepartment() == null ? null : event.primaryDepartment().code(),
                    event.primaryDepartment() == null ? null : event.primaryDepartment().name()), event.contentCount(),
                    event.platforms(), manualReviewRequired, List.copyOf(warnings));
        });
    }

    public AssistantToolResult<AssistantToolData.LatestRisk> getLatestRisk(String eventPublicId) {
        long started = System.nanoTime();
        try {
            EventRiskAssessmentResponse risk = riskQueryService.latest(new EventPublicId(eventPublicId));
            List<String> features = risk.factorContributions().stream().filter(RiskFactorContributionResponse::available)
                    .map(RiskFactorContributionResponse::factorCode).distinct().toList();
            List<String> missing = risk.factorContributions().stream().filter(value -> !value.available())
                    .map(RiskFactorContributionResponse::factorCode).distinct().toList();
            List<String> reasons = new ArrayList<>();
            risk.factorContributions().stream().map(RiskFactorContributionResponse::reason)
                    .map(this::userFacingRiskReason).filter(value -> !blank(value)).forEach(reasons::add);
            risk.evidence().stream().map(RiskEvidenceResponse::description)
                    .map(this::userFacingRiskReason).filter(value -> !blank(value)).forEach(reasons::add);
            reasons = reasons.stream().distinct().limit(5).toList();
            String source = risk.analysisSource();
            boolean model = containsSource(source, "MODEL") || risk.factorContributions().stream().anyMatch(value -> containsSource(value.source(), "MODEL"));
            boolean fallback = containsSource(source, "FALLBACK") || risk.factorContributions().stream().anyMatch(value -> containsSource(value.source(), "FALLBACK"));
            List<String> warnings = new ArrayList<>();
            if (fallback) warnings.add("风险评估包含 FALLBACK 来源。");
            if (!missing.isEmpty()) warnings.add("部分风险特征不可用：" + String.join("、", missing));
            AssistantToolData.LatestRisk data = new AssistantToolData.LatestRisk(true, risk.assessmentId(),
                    risk.currentRisk().levelCode(), risk.potentialRisk().levelCode(), List.copyOf(reasons), features, missing,
                    source, risk.assessmentKey(), risk.ruleVersion(), model, fallback, model && fallback,
                    risk.confidence(), risk.dataCompleteness().overall(), risk.assessmentTime(), List.copyOf(warnings));
            return success(AssistantTool.GET_LATEST_RISK, eventPublicId, started, data);
        } catch (EventRiskAssessmentNotFoundException exception) {
            return success(AssistantTool.GET_LATEST_RISK, eventPublicId, started, new AssistantToolData.LatestRisk(false,
                    null, null, null, List.of(), List.of(), List.of(), null, null, null, false, false, false,
                    null, null, null, List.of("当前事件尚无有效风险评估。")));
        } catch (RuntimeException exception) {
            return failure(AssistantTool.GET_LATEST_RISK, eventPublicId, started, "DATA_UNAVAILABLE");
        }
    }

    public AssistantToolResult<AssistantToolData.LatestReview> getLatestReview(String eventPublicId) {
        return invoke(AssistantTool.GET_LATEST_REVIEW, eventPublicId, () -> {
            Map<String, Object> review = workflowService.latestReview(eventPublicId);
            if (review == null) return new AssistantToolData.LatestReview(false, null, "NOT_REVIEWED", null, null,
                    null, null, null, null, List.of("尚未人工复核。"));
            return new AssistantToolData.LatestReview(true, text(review, "reviewId"), text(review, "reviewDecision"),
                    text(review, "manualCurrentRiskLevel"), text(review, "manualPotentialRiskLevel"), null,
                    text(review, "reviewComment"), text(review, "reviewer"), text(review, "reviewedAt"),
                    List.of("当前复核记录不包含人工确认 issueCode。"));
        });
    }

    public AssistantToolResult<AssistantToolData.LatestRouting> getLatestRouting(String eventPublicId) {
        return invoke(AssistantTool.GET_LATEST_ROUTING, eventPublicId, () -> {
            Map<String, Object> routing = workflowService.latestRouting(eventPublicId);
            if (routing == null) return new AssistantToolData.LatestRouting(false, null, null, List.of(), List.of(), false,
                    null, true, null, List.of("尚未路由。"));
            boolean confirmed = Boolean.TRUE.equals(routing.get("manualConfirmed"));
            boolean pending = !confirmed || Boolean.TRUE.equals(routing.get("manualReviewRequired"));
            return new AssistantToolData.LatestRouting(true, text(routing, "routingId"), departmentMap(routing.get("finalPrimaryDepartment")),
                    departmentList(routing.get("finalAssistDepartments")), routeReasons(routing.get("routeReasons")), confirmed,
                    null, pending, text(routing, "createdAt"), pending ? List.of("路由尚待人工确认或复核。") : List.of());
        });
    }

    public AssistantToolResult<AssistantToolData.EventWorkOrders> getEventWorkOrders(String eventPublicId) {
        return invoke(AssistantTool.GET_EVENT_WORK_ORDERS, eventPublicId, () -> {
            List<Map<String, Object>> rows = workflowService.workOrders(eventPublicId);
            List<AssistantToolData.WorkOrder> workOrders = rows.stream().map(row -> new AssistantToolData.WorkOrder(
                    text(row, "workOrderId"), text(row, "title"), text(row, "status"),
                    department(text(row, "primaryDepartment"), null), text(row, "assignee"), text(row, "createdAt"), null,
                    text(row, "completedAt"), null, null,
                    List.of("当前工单服务未提供截止时间、未完成步骤和逾期字段。"))).toList();
            return new AssistantToolData.EventWorkOrders(!workOrders.isEmpty(), workOrders.size(), workOrders,
                    workOrders.isEmpty() ? List.of("当前事件没有关联工单。") : List.of());
        });
    }

    public AssistantToolResult<AssistantToolData.EventTimeline> getEventTimeline(String eventPublicId) {
        return invoke(AssistantTool.GET_EVENT_TIMELINE, eventPublicId, () -> {
            List<AssistantToolData.TimelineItem> values = workflowService.timeline(eventPublicId).stream().map(row ->
                    new AssistantToolData.TimelineItem(text(row, "public_id"), text(row, "operation_type"),
                            text(row, "operation_summary"), text(row, "operator"), text(row, "related_public_id"),
                            text(row, "created_at"))).toList();
            return new AssistantToolData.EventTimeline(!values.isEmpty(), values, values.isEmpty()
                    ? List.of("尚无已记录的事件时间线。") : List.of());
        });
    }

    private <T extends AssistantToolData> AssistantToolResult<T> invoke(AssistantTool tool, String resourcePublicId, Supplier<T> supplier) {
        long started = System.nanoTime();
        try {
            return success(tool, resourcePublicId, started, supplier.get());
        } catch (EventNotFoundException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            return failure(tool, resourcePublicId, started, "DATA_UNAVAILABLE");
        }
    }

    private <T extends AssistantToolData> AssistantToolResult<T> success(AssistantTool tool, String resourcePublicId, long started, T data) {
        long duration = elapsed(started);
        log(tool, true, duration, resourcePublicId, null);
        return new AssistantToolResult<>(tool, true, duration, resourcePublicId, null, data);
    }

    private <T extends AssistantToolData> AssistantToolResult<T> failure(AssistantTool tool, String resourcePublicId, long started, String errorType) {
        long duration = elapsed(started);
        log(tool, false, duration, resourcePublicId, errorType);
        return new AssistantToolResult<>(tool, false, duration, resourcePublicId, errorType, null);
    }

    private void log(AssistantTool tool, boolean success, long durationMs, String resourcePublicId, String errorType) {
        LOGGER.info("assistant_tool_call tool={} success={} durationMs={} resourcePublicId={} errorType={}",
                tool.code(), success, durationMs, safe(resourcePublicId), errorType == null ? "-" : errorType);
    }

    private long elapsed(long started) { return (System.nanoTime() - started) / 1_000_000L; }
    private boolean containsSource(String value, String token) { return value != null && value.toUpperCase(Locale.ROOT).contains(token); }
    private String userFacingRiskReason(String value) {
        if (blank(value)) return null;
        String normalized = value.trim();
        return switch (normalized) {
            case "SEMANTIC_EVIDENCE_RELIABILITY_NOT_PERSISTED" -> "语义研判证据尚未完整保存，风险结论仍需人工复核";
            case "LESS_THAN_TWO_EVENT_TIME_POINTS" -> "可用事件时间点不足，暂时无法可靠判断风险变化趋势";
            case "NO_CASE_LIBRARY_OR_SIMILARITY_INDEX" -> "暂无可用于比对的历史案例或相似度索引";
            case "selected RULE_FALLBACK analysis" -> "部分成员内容采用规则降级研判";
            case "observable propagation relation" -> "事件已出现可观测的传播关联";
            case "selected LLM_SUCCESS analysis", "PRIMARY_CONTENT member", "event metric input",
                    "member publisher metadata" -> null;
            default -> containsInternalToken(normalized) ? null : normalized;
        };
    }
    private boolean containsInternalToken(String value) {
        return value.matches("[A-Z0-9_]+") || value.startsWith("selected ") || value.endsWith(" input")
                || value.endsWith(" member") || value.endsWith(" metadata");
    }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String safe(String value) { return value == null ? "-" : value.replaceAll("[\\r\\n\\t]", "_").substring(0, Math.min(value.length(), 128)); }
    private String text(Map<String, Object> row, String key) { Object value = row == null ? null : row.get(key); return value == null ? null : String.valueOf(value); }
    private AssistantToolData.Department department(String code, String name) { return code == null && name == null ? null : new AssistantToolData.Department(code, name); }
    @SuppressWarnings("unchecked") private AssistantToolData.Department departmentMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) return null;
        return department(string(map, "code"), string(map, "name"));
    }
    @SuppressWarnings("unchecked") private List<AssistantToolData.Department> departmentList(Object value) {
        if (!(value instanceof Collection<?> values)) return List.of();
        return values.stream().filter(Map.class::isInstance).map(item -> departmentMap(item)).filter(item -> item != null).toList();
    }
    @SuppressWarnings("unchecked") private List<String> routeReasons(Object value) {
        if (!(value instanceof Collection<?> values)) return List.of();
        return values.stream().filter(Map.class::isInstance).map(item -> string((Map<?, ?>) item, "detail")).filter(item -> !blank(item)).toList();
    }
    private String string(Map<?, ?> row, String key) { Object value = row.get(key); return value == null ? null : String.valueOf(value); }
}
