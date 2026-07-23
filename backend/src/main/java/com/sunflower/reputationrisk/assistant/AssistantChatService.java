package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.*;
import com.sunflower.reputationrisk.event.risk.query.EventPublicId;
import com.sunflower.reputationrisk.auth.LocalUser;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Deterministic intent routing plus optional model wording over real, read-only tool results. */
@Service
@Profile({"local", "mock-local"})
public class AssistantChatService {
    private static final List<String> QUICK_QUESTIONS = List.of(
            "这个事件目前是什么状态？", "为什么是这个风险等级？", "是否已经完成人工复核？",
            "哪个部门负责？", "工单处理到哪一步？", "下一步应该做什么？");
    private final AssistantProperties properties;
    private final AssistantResourceAccessChecker accessChecker;
    private final AssistantBusinessTools tools;
    private final AssistantAnswerGenerator answerGenerator;

    public AssistantChatService(AssistantProperties properties, AssistantResourceAccessChecker accessChecker,
                                AssistantBusinessTools tools, AssistantAnswerGenerator answerGenerator) {
        this.properties = properties;
        this.accessChecker = accessChecker;
        this.tools = tools;
        this.answerGenerator = answerGenerator;
    }

    public AssistantChatResponse chat(AssistantChatRequest request, LocalUser user) {
        if (!properties.isEnabled()) throw new AssistantDisabledException();
        if (request.pageType() != AssistantPageType.EVENT_DETAIL) throw new IllegalArgumentException("pageType is not supported");
        EventPublicId eventId = new EventPublicId(request.resourcePublicId());
        accessChecker.verifyReadable(request.pageType(), eventId.value(), user);

        List<AssistantToolResult<? extends AssistantToolData>> results = new ArrayList<>();
        AssistantToolResult<AssistantToolData.EventContext> contextResult = tools.getEventContext(eventId.value());
        results.add(contextResult);
        AssistantToolData.EventContext context = requireData(contextResult);
        String question = request.question().toLowerCase(Locale.ROOT).replaceAll("\\s+", "");

        AssistantToolResult<AssistantToolData.LatestRisk> risk = null;
        AssistantToolResult<AssistantToolData.LatestReview> review = null;
        AssistantToolResult<AssistantToolData.LatestRouting> routing = null;
        AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders = null;
        boolean statusQuestion = asksStatus(question);
        if (asksRisk(question) || asksNext(question) || statusQuestion) { risk = tools.getLatestRisk(eventId.value()); results.add(risk); }
        if (asksReview(question) || asksNext(question) || statusQuestion) { review = tools.getLatestReview(eventId.value()); results.add(review); }
        if (asksRouting(question) || asksNext(question) || statusQuestion) { routing = tools.getLatestRouting(eventId.value()); results.add(routing); }
        if (asksWorkOrders(question) || asksNext(question) || statusQuestion) { workOrders = tools.getEventWorkOrders(eventId.value()); results.add(workOrders); }
        if (asksTimeline(question)) results.add(tools.getEventTimeline(eventId.value()));

        List<AssistantReference> references = references(contextResult, risk, review, routing, workOrders);
        List<AssistantWarning> warnings = warnings(context, risk, review, routing, workOrders, results);
        AssistantAnswerGenerator.Result generated = answerGenerator.generate(request.question(), List.copyOf(results));
        if (generated.answer() != null && conflictsWithConfirmedWorkflow(generated.answer(), routing, workOrders)) {
            generated = AssistantAnswerGenerator.Result.failed("MODEL_FACT_CONFLICT");
        }
        AssistantAnswerMode mode = generated.answer() == null ? AssistantAnswerMode.TEMPLATE_FALLBACK : AssistantAnswerMode.MODEL;
        String answer = generated.answer() == null ? template(context, risk, review, routing, workOrders, question) : generated.answer();
        if (mode == AssistantAnswerMode.TEMPLATE_FALLBACK) {
            warnings.add(0, warning(AssistantWarningCode.TEMPLATE_FALLBACK, AssistantWarningLevel.INFO,
                    fallbackMessage(generated)));
        }
        return new AssistantChatResponse(answer, mode, references, warnings,
                results.stream().map(AssistantToolResult::tool).distinct().toList(), results, QUICK_QUESTIONS,
                actions(context, review, routing, workOrders));
    }

    private String fallbackMessage(AssistantAnswerGenerator.Result generated) {
        if (!generated.attempted()) return "大模型未启用，本次基于事件实时数据生成模板回答。";
        return switch (generated.failureType() == null ? "" : generated.failureType()) {
            case "MODEL_GATEWAY_UNAVAILABLE" -> "大模型连接未就绪，本次基于事件实时数据生成模板回答。";
            case "MODEL_NETWORK_TIMEOUT" -> "大模型响应超时，本次基于事件实时数据生成模板回答。";
            case "MODEL_NETWORK_ERROR" -> "大模型服务暂时无法连接，本次基于事件实时数据生成模板回答。";
            case "MODEL_MODEL_HTTP_ERROR" -> "大模型服务返回异常，本次基于事件实时数据生成模板回答。";
            case "MODEL_CONFIGURATION_ERROR" -> "大模型配置或凭据不可用，本次基于事件实时数据生成模板回答。";
            case "MODEL_EMPTY_RESPONSE", "MODEL_INVALID_JSON", "MODEL_INVALID_STRUCTURE" -> "大模型返回内容不符合回答要求，本次基于事件实时数据生成模板回答。";
            case "MODEL_FACT_CONFLICT" -> "大模型回答与已确认路由或工单进度不一致，本次基于事件实时数据生成模板回答。";
            default -> "大模型调用失败，本次基于事件实时数据生成模板回答。";
        };
    }

    private AssistantToolData.EventContext requireData(AssistantToolResult<AssistantToolData.EventContext> result) {
        if (!result.success() || result.data() == null) throw new IllegalStateException("event context is unavailable");
        return result.data();
    }

    private String template(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk,
                            AssistantToolResult<AssistantToolData.LatestReview> review,
                            AssistantToolResult<AssistantToolData.LatestRouting> routing,
                            AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders, String question) {
        StringBuilder answer = new StringBuilder("已确认事实：事件“").append(context.title()).append("”当前状态为")
                .append(statusLabel(context.status())).append("，业务分类为").append(businessCategory(context))
                .append("，共有").append(context.memberCount()).append("条成员内容，覆盖")
                .append(context.platforms().stream().map(this::platformLabel).distinct().reduce((a, b) -> a + "、" + b).orElse("暂无平台数据"))
                .append("。\n");
        if (risk != null) appendRisk(answer, risk);
        if (review != null) appendReview(answer, review);
        if (routing != null) appendRouting(answer, routing);
        if (workOrders != null) appendWorkOrders(answer, workOrders);
        if (asksNext(question)) appendNextStep(answer, review, routing, workOrders);
        answer.append("以上为只读上下文汇总；未执行或确认任何业务操作。");
        return answer.toString();
    }

    private void appendRisk(StringBuilder answer, AssistantToolResult<AssistantToolData.LatestRisk> result) {
        if (!result.success()) { answer.append("规则/模型研判：最新风险评估暂不可用。\n"); return; }
        AssistantToolData.LatestRisk risk = result.data();
        if (!risk.exists()) { answer.append("规则/模型研判：当前事件尚无有效风险评估。\n"); return; }
        answer.append("风险研判：当前风险为").append(riskLabel(risk.currentRiskLevel())).append("，潜在风险为")
                .append(riskLabel(risk.potentialRiskLevel())).append("。\n");
        List<String> readableReasons = risk.riskReasons().stream().filter(this::containsChinese).distinct().limit(5).toList();
        if (!readableReasons.isEmpty()) answer.append("风险原因：").append(String.join("；", readableReasons)).append("。\n");
        if (!risk.missingFeatures().isEmpty()) answer.append("研判说明：部分风险信息尚不完整，当前结论仍需结合人工复核。\n");
    }

    private void appendReview(StringBuilder answer, AssistantToolResult<AssistantToolData.LatestReview> result) {
        if (!result.success()) { answer.append("人工复核：记录暂不可用。\n"); return; }
        AssistantToolData.LatestReview review = result.data();
        if (!review.exists()) { answer.append("人工复核：尚未复核。\n"); return; }
        answer.append("人工复核：状态为").append(reviewStatusLabel(review.reviewStatus())).append("，人工确认的当前风险为")
                .append(riskLabel(review.manualCurrentRiskLevel())).append("，人工确认的潜在风险为").append(riskLabel(review.manualPotentialRiskLevel()))
                .append("，复核人 ").append(value(review.reviewerDisplayName())).append("。\n");
    }

    private void appendRouting(StringBuilder answer, AssistantToolResult<AssistantToolData.LatestRouting> result) {
        if (!result.success()) { answer.append("部门路由：记录暂不可用。\n"); return; }
        AssistantToolData.LatestRouting routing = result.data();
        if (!routing.exists()) { answer.append("部门路由：尚未路由。\n"); return; }
        answer.append("部门路由：主责 ").append(department(routing.primaryDepartment())).append("，协同 ")
                .append(routing.assistDepartments().isEmpty() ? "无" : routing.assistDepartments().stream().map(this::department).reduce((a, b) -> a + "、" + b).orElse("无"))
                .append("，").append(routing.manuallyConfirmed() ? "已人工确认" : "待人工确认").append("。\n");
    }

    private void appendWorkOrders(StringBuilder answer, AssistantToolResult<AssistantToolData.EventWorkOrders> result) {
        if (!result.success()) { answer.append("关联工单：记录暂不可用。\n"); return; }
        AssistantToolData.EventWorkOrders orders = result.data();
        if (!orders.exists()) { answer.append("关联工单：尚未创建。\n"); return; }
        answer.append("关联工单：共 ").append(orders.count()).append(" 条；状态为 ")
                .append(orders.workOrders().stream().map(order -> workOrderStatusLabel(order.status())).reduce((a, b) -> a + "、" + b).orElse("暂无数据")).append("。\n");
    }

    private void appendNextStep(StringBuilder answer, AssistantToolResult<AssistantToolData.LatestReview> review,
                                AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                AssistantToolResult<AssistantToolData.EventWorkOrders> orders) {
        answer.append("下一步建议：");
        if (review == null || !review.success() || !review.data().exists()) answer.append("先由人工完成风险复核；");
        else if (routing == null || !routing.success() || !routing.data().exists() || routing.data().pendingConfirmation()) answer.append("在人工确认后完成部门路由；");
        else if (orders == null || !orders.success() || !orders.data().exists()) answer.append("由人工判断是否需要创建处置工单；");
        else answer.append("持续跟踪现有工单与事件变化，并由人工决定后续处置；");
        answer.append("该建议不执行任何操作。\n");
    }

    private List<AssistantReference> references(AssistantToolResult<AssistantToolData.EventContext> context,
                                                  AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                                  AssistantToolResult<AssistantToolData.LatestReview> review,
                                                  AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                                  AssistantToolResult<AssistantToolData.EventWorkOrders> orders) {
        List<AssistantReference> values = new ArrayList<>();
        values.add(reference(AssistantReferenceType.EVENT, context.data().eventPublicId(), context.data().title(), context.data().summary()));
        if (risk != null && risk.success() && risk.data().exists()) values.add(reference(AssistantReferenceType.RISK_ASSESSMENT, risk.data().riskAssessmentPublicId(), "最新风险评估", risk.data().assessmentKey()));
        if (review != null && review.success() && review.data().exists()) values.add(reference(AssistantReferenceType.REVIEW, review.data().reviewPublicId(), "最新人工复核", review.data().reviewStatus()));
        if (routing != null && routing.success() && routing.data().exists()) values.add(reference(AssistantReferenceType.ROUTING, routing.data().routingPublicId(), "最新部门路由", routing.data().manuallyConfirmed() ? "已人工确认" : "待人工确认"));
        if (orders != null && orders.success()) orders.data().workOrders().forEach(order -> values.add(reference(AssistantReferenceType.WORK_ORDER, order.workOrderPublicId(), order.title(), order.status())));
        return values;
    }

    private List<AssistantWarning> warnings(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                              AssistantToolResult<AssistantToolData.LatestReview> review,
                                              AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                              AssistantToolResult<AssistantToolData.EventWorkOrders> orders,
                                              List<AssistantToolResult<? extends AssistantToolData>> results) {
        List<AssistantWarning> values = new ArrayList<>();
        if (context.issueCode() == null || context.issueCode().isBlank()) values.add(warning(AssistantWarningCode.ISSUE_CODE_MISSING, AssistantWarningLevel.WARNING, "事件缺少 issueCode。"));
        if (risk != null && risk.success() && risk.data().exists()) {
            if (risk.data().fallbackResultIncluded()) values.add(warning(AssistantWarningCode.RISK_FALLBACK_INCLUDED, AssistantWarningLevel.WARNING, "风险评估包含 FALLBACK 来源。"));
            if (!risk.data().missingFeatures().isEmpty()) values.add(warning(AssistantWarningCode.RISK_FEATURES_INSUFFICIENT, AssistantWarningLevel.WARNING, "部分风险特征不足。"));
        }
        if (review != null && review.success() && !review.data().exists()) values.add(warning(AssistantWarningCode.NO_MANUAL_REVIEW, AssistantWarningLevel.INFO, "尚未人工复核。"));
        if (routing != null && routing.success() && !routing.data().exists()) values.add(warning(AssistantWarningCode.NO_ROUTING, AssistantWarningLevel.INFO, "尚未路由。"));
        if (orders != null && orders.success() && !orders.data().exists()) values.add(warning(AssistantWarningCode.NO_WORK_ORDERS, AssistantWarningLevel.INFO, "当前没有关联工单。"));
        if (results.stream().filter(Objects::nonNull).anyMatch(result -> !result.success())) values.add(warning(AssistantWarningCode.PARTIAL_DATA_NOT_VISIBLE, AssistantWarningLevel.WARNING, "部分只读工具数据暂不可用。"));
        return values;
    }

    private List<AssistantSuggestedAction> actions(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestReview> review,
                                                    AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                                    AssistantToolResult<AssistantToolData.EventWorkOrders> orders) {
        String eventId = context.eventPublicId();
        List<AssistantSuggestedAction> values = new ArrayList<>(List.of(action(AssistantSuggestedActionCode.OPEN_EVENT_DETAIL, "查看事件详情", "查看当前事件上下文。", eventId),
                action(AssistantSuggestedActionCode.REFRESH_ASSISTANT_CONTEXT, "刷新助手上下文", "重新读取当前事件的只读数据。", eventId)));
        if (review != null && review.success() && !review.data().exists()) values.add(action(AssistantSuggestedActionCode.OPEN_EVENT_REVIEW, "打开人工复核", "进入人工复核页面，由人工决定是否提交。", eventId));
        if (routing != null && routing.success() && (!routing.data().exists() || routing.data().pendingConfirmation())) values.add(action(AssistantSuggestedActionCode.OPEN_ROUTING_DETAIL, "查看部门路由", "查看或人工确认路由。", eventId));
        if (orders != null && orders.success()) {
            if (orders.data().exists()) values.add(action(AssistantSuggestedActionCode.OPEN_WORK_ORDER_DETAIL, "查看关联工单", "仅打开已有工单详情。",
                    orders.data().workOrders().getFirst().workOrderPublicId(), AssistantPageType.WORK_ORDER_DETAIL));
            else values.add(action(AssistantSuggestedActionCode.OPEN_WORK_ORDER_CREATE, "打开工单创建", "仅跳转至人工创建入口，不自动创建工单。", eventId));
        }
        return values;
    }

    private AssistantSuggestedAction action(AssistantSuggestedActionCode code, String label, String description, String eventId) {
        return action(code, label, description, eventId, AssistantPageType.EVENT_DETAIL);
    }
    private AssistantSuggestedAction action(AssistantSuggestedActionCode code, String label, String description, String publicId, AssistantPageType targetPageType) {
        return new AssistantSuggestedAction(code, label, description, targetPageType, publicId, true);
    }
    private AssistantReference reference(AssistantReferenceType type, String id, String title, String summary) { return new AssistantReference(type, id, title, summary); }
    private AssistantWarning warning(AssistantWarningCode code, AssistantWarningLevel level, String message) { return new AssistantWarning(code, level, message); }
    private boolean asksRisk(String value) { return contains(value, "风险", "趋势", "烈度"); }
    private boolean asksStatus(String value) { return contains(value, "状态", "现状", "进展", "目前", "当前"); }
    private boolean asksReview(String value) { return contains(value, "复核", "人工审核"); }
    private boolean asksRouting(String value) { return contains(value, "路由", "部门", "负责"); }
    private boolean asksWorkOrders(String value) { return contains(value, "工单", "处置"); }
    private boolean asksTimeline(String value) { return contains(value, "时间线", "发展", "经过", "传播"); }
    private boolean asksNext(String value) { return contains(value, "下一步", "接下来", "应该做什么"); }
    private boolean contains(String value, String... terms) { for (String term : terms) if (value.contains(term)) return true; return false; }
    private boolean conflictsWithConfirmedWorkflow(String answer, AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                                   AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders) {
        boolean saysPrimaryIsUnknown = answer.matches("(?s).*(?:主责|负责).{0,12}(?:尚未确定|未确定|待确认|未明确).*" );
        if (routing != null && routing.success() && routing.data().exists() && routing.data().manuallyConfirmed()
                && routing.data().primaryDepartment() != null && saysPrimaryIsUnknown) return true;
        boolean processing = workOrders != null && workOrders.success() && workOrders.data().exists()
                && workOrders.data().workOrders().stream().anyMatch(order -> "ACCEPTED".equals(order.status()) || "IN_PROGRESS".equals(order.status()));
        return processing && answer.matches("(?s).*(?:事件|工单).{0,12}(?:待处理|尚未处理|未开始处理).*" );
    }
    private String value(String input) { return input == null || input.isBlank() ? "暂无数据" : input; }
    private String businessCategory(AssistantToolData.EventContext context) {
        return value(context.businessCategoryName() == null || context.businessCategoryName().isBlank()
                ? context.businessCategoryCode() : context.businessCategoryName());
    }
    private String statusLabel(String value) {
        return switch (value == null ? "" : value) {
            case "NEW" -> "新建"; case "ANALYZED" -> "已分析"; case "REVIEW" -> "待人工复核";
            case "ROUTED" -> "已路由"; case "PROCESSING" -> "处理中"; case "OBSERVING" -> "观察中";
            case "CLOSED" -> "已关闭"; default -> "暂无明确状态";
        };
    }
    private String riskLabel(String value) {
        return switch (value == null ? "" : value) {
            case "LOW" -> "低风险"; case "MEDIUM" -> "中风险"; case "HIGH" -> "高风险";
            case "CRITICAL" -> "重大风险"; default -> "暂无明确等级";
        };
    }
    private String reviewStatusLabel(String value) {
        return switch (value == null ? "" : value) {
            case "CONFIRMED" -> "已确认"; case "MODIFIED" -> "已调整"; case "NOT_REVIEWED" -> "尚未复核";
            default -> "暂无明确状态";
        };
    }
    private String workOrderStatusLabel(String value) {
        return switch (value == null ? "" : value) {
            case "DRAFT" -> "草稿"; case "ASSIGNED" -> "待接单"; case "ACCEPTED" -> "已接单";
            case "IN_PROGRESS" -> "处理中"; case "COMPLETED" -> "已完成"; case "REJECTED" -> "已退回";
            case "REROUTED" -> "已重路由"; case "CANCELLED" -> "已取消"; default -> "暂无明确状态";
        };
    }
    private String platformLabel(String value) {
        return switch (value == null ? "" : value) {
            case "BAIDU_TIEBA" -> "百度贴吧"; case "DOUYIN" -> "抖音"; case "HEIMAO" -> "黑猫投诉";
            case "KUAISHOU" -> "快手"; case "XIAOHONGSHU" -> "小红书"; case "ZHIHU" -> "知乎";
            case "WEIBO" -> "微博"; case "WECHAT" -> "微信"; case "NEWS" -> "新闻媒体";
            default -> value == null || value.isBlank() ? "未知平台" : "其他平台";
        };
    }
    private boolean containsChinese(String value) { return value != null && value.matches(".*[\\u4e00-\\u9fff].*"); }
    private String department(AssistantToolData.Department value) { return value == null ? "待确认" : value.name() == null ? value.code() : value.name(); }
}
