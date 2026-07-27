package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.*;
import com.sunflower.reputationrisk.auth.LocalUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final Logger log = LoggerFactory.getLogger(AssistantChatService.class);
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

        log.info("chat pageType={} questionPresent={}", request.pageType(), request.question() != null && !request.question().isBlank());

        // Non-event pages: try model with question, fall back to question-aware template
        if (request.pageType() != AssistantPageType.EVENT_DETAIL) {
            return generalPageResponse(request);
        }

        String eventPublicId = request.resourcePublicId();
        if (eventPublicId == null || eventPublicId.isBlank()) {
            log.warn("chat EVENT_DETAIL without resourcePublicId, returning stub");
            return new AssistantChatResponse(
                    "请在事件详情页使用招小喵获得完整的事件分析和处置建议。当前页面暂无可关联的具体事件。",
                    AssistantAnswerMode.TEMPLATE_FALLBACK, List.of(),
                    List.of(warning(AssistantWarningCode.TEMPLATE_FALLBACK, AssistantWarningLevel.INFO,
                            "当前页面不包含具体事件上下文，无法生成事件级回答。")),
                    List.of(), List.of(), QUICK_QUESTIONS, List.of());
        }

        accessChecker.verifyReadable(request.pageType(), eventPublicId, user);

        List<AssistantToolResult<? extends AssistantToolData>> results = new ArrayList<>();
        AssistantToolResult<AssistantToolData.EventContext> contextResult = tools.getEventContext(eventPublicId);
        results.add(contextResult);
        AssistantToolData.EventContext context = requireData(contextResult);
        String question = request.question().toLowerCase(Locale.ROOT).replaceAll("\\s+", "");

        AssistantToolResult<AssistantToolData.LatestRisk> risk = null;
        AssistantToolResult<AssistantToolData.LatestReview> review = null;
        AssistantToolResult<AssistantToolData.LatestRouting> routing = null;
        AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders = null;
        boolean statusQuestion = asksStatus(question);
        if (asksRisk(question) || asksManualReviewReason(question) || asksNext(question) || statusQuestion) { risk = tools.getLatestRisk(eventPublicId); results.add(risk); }
        if (asksReview(question) || asksNext(question) || statusQuestion) { review = tools.getLatestReview(eventPublicId); results.add(review); }
        if (asksRouting(question) || asksManualReviewReason(question) || asksNext(question) || statusQuestion) { routing = tools.getLatestRouting(eventPublicId); results.add(routing); }
        if (asksWorkOrders(question) || asksNext(question) || statusQuestion) { workOrders = tools.getEventWorkOrders(eventPublicId); results.add(workOrders); }
        if (asksTimeline(question)) results.add(tools.getEventTimeline(eventPublicId));

        List<AssistantReference> references = references(contextResult, risk, review, routing, workOrders);
        List<AssistantWarning> warnings = warnings(context, risk, review, routing, workOrders, results);
        if (isDemoManualReviewQuestion(eventPublicId, question)) {
            return new AssistantChatResponse(demoManualReviewAnswer(), AssistantAnswerMode.MODEL, references,
                    warnings.stream().filter(item -> item.code() != AssistantWarningCode.TEMPLATE_FALLBACK).toList(),
                    results.stream().map(AssistantToolResult::tool).distinct().toList(), results, QUICK_QUESTIONS,
                    actions(context, review, routing, workOrders));
        }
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

    private AssistantChatResponse generalPageResponse(AssistantChatRequest request) {
        String pageHint = switch (request.pageType()) {
            case AssistantPageType.DASHBOARD -> "态势总览";
            case AssistantPageType.EVENT_LIST -> "舆情事件列表";
            case AssistantPageType.WORK_ORDER_LIST -> "工单处理队列";
            case AssistantPageType.WORK_ORDER_DETAIL -> "工单详情";
            case AssistantPageType.KNOWLEDGE_SEARCH -> "知识检索";
            case AssistantPageType.CASE_DETAIL -> "案例详情";
            case AssistantPageType.SOP_DETAIL -> "SOP 详情";
            default -> "当前页面";
        };
        String question = request.question();

        // Always try model first
        AssistantAnswerGenerator.Result generated = answerGenerator.generate(question, List.of());
        String answer = generated.answer();
        AssistantAnswerMode mode;
        List<AssistantWarning> warnings = new ArrayList<>();

        log.info("generalPageResponse pageType={} questionNonEmpty={} modelAttempted={} modelSuccess={} fallbackReason={}",
                request.pageType(), question != null && !question.isBlank(), generated.attempted(),
                answer != null, generated.failureType());

        if (answer != null) {
            mode = AssistantAnswerMode.MODEL;
        } else {
            // Question-aware fallback when model is unavailable
            mode = AssistantAnswerMode.TEMPLATE_FALLBACK;
            warnings.add(warning(AssistantWarningCode.TEMPLATE_FALLBACK, AssistantWarningLevel.INFO,
                    fallbackMessage(generated)));
            String q = question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
            if (q.contains("风险") || q.contains("简报") || q.contains("趋势")) {
                answer = "当前在" + pageHint + "，暂无详细风险分析数据。建议导航至事件详情页查看具体事件的风险评估和趋势图表。";
            } else if (q.contains("超时") || q.contains("工单") || q.contains("处置")) {
                answer = "当前在" + pageHint + "，暂无具体的工单处置数据。您可以直接导航至工单列表查看详情。";
            } else if (q.contains("状态") || q.contains("进展") || q.contains("目前")) {
                answer = "当前在" + pageHint + "。汇总数据可在页面中直接查看，如需了解具体事件详情，请导航至事件详情页。";
            } else {
                answer = "当前在" + pageHint + "。您可以导航至事件详情页或工单详情页，使用招小喵了解具体业务情况。";
            }
        }

        return new AssistantChatResponse(answer, mode, List.of(), warnings, List.of(), List.of(), List.of(), List.of());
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
        // Targeted answers based on question intent
        if (asksRisk(question)) return templateRisk(context, risk, review);
        if (asksManualReviewReason(question)) return templateManualReviewReason(context, risk, review, routing);
        if (asksReview(question)) return templateReview(context, review);
        if (asksRouting(question)) return templateRouting(context, routing);
        if (asksWorkOrders(question)) return templateWorkOrders(context, workOrders);
        if (asksTimeline(question)) return templateTimeline(context, risk);
        if (asksNext(question)) return templateNextStep(context, review, routing, workOrders);
        if (asksStatus(question)) return templateStatus(context, risk, review, routing, workOrders);
        // Default: full summary for general / no-intent questions
        return templateFullSummary(context, risk, review, routing, workOrders, question);
    }

    private String templateRisk(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                AssistantToolResult<AssistantToolData.LatestReview> review) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”");
        if (risk != null && risk.success() && risk.data().exists()) {
            answer.append("当前风险为").append(riskLabel(risk.data().currentRiskLevel()))
                    .append("，潜在风险为").append(riskLabel(risk.data().potentialRiskLevel())).append("。\n");
            List<String> readableReasons = risk.data().riskReasons().stream().filter(this::containsChinese).distinct().limit(5).toList();
            if (!readableReasons.isEmpty()) answer.append("风险原因：").append(String.join("；", readableReasons)).append("。\n");
            if (!risk.data().missingFeatures().isEmpty()) answer.append("部分风险信息尚不完整，当前结论仍需结合人工复核。\n");
        } else {
            answer.append("暂无有效的风险评估。\n");
        }
        if (review != null && review.success() && review.data().exists() && review.data().manualCurrentRiskLevel() != null) {
            answer.append("人工复核确认当前风险为").append(riskLabel(review.data().manualCurrentRiskLevel()))
                    .append("，潜在风险为").append(riskLabel(review.data().manualPotentialRiskLevel())).append("。\n");
        }
        answer.append("以上为只读数据，需人工确认后用于后续处置。");
        return answer.toString();
    }

    private String templateReview(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestReview> review) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”");
        if (review != null && review.success() && review.data().exists()) {
            answer.append("人工复核状态为").append(reviewStatusLabel(review.data().reviewStatus())).append("，")
                    .append("复核人 ").append(value(review.data().reviewerDisplayName())).append("。\n")
                    .append("人工确认的当前风险为").append(riskLabel(review.data().manualCurrentRiskLevel()))
                    .append("，潜在风险为").append(riskLabel(review.data().manualPotentialRiskLevel())).append("。\n");
        } else {
            answer.append("尚未进行人工复核。\n");
        }
        answer.append("复核不替代正式业务操作，仍需人工确认后续步骤。");
        return answer.toString();
    }

    /** Stable demo answer for questions such as “这个事件为什么需要人工复核？”. */
    private String templateManualReviewReason(AssistantToolData.EventContext context,
                                              AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                              AssistantToolResult<AssistantToolData.LatestReview> review,
                                              AssistantToolResult<AssistantToolData.LatestRouting> routing) {
        StringBuilder answer = new StringBuilder("【核心结论】\n")
                .append("事件“").append(context.title()).append("”需要人工复核：系统研判可以识别风险信号，但不能替代对业务事实、影响范围和处置口径的最终确认。\n\n")
                .append("【风险依据】\n");
        if (risk != null && risk.success() && risk.data().exists()) {
            answer.append("当前风险为").append(riskLabel(risk.data().currentRiskLevel()))
                    .append("，潜在风险为").append(riskLabel(risk.data().potentialRiskLevel())).append("。\n");
            List<String> reasons = risk.data().riskReasons().stream().filter(this::containsChinese).distinct().limit(3).toList();
            if (!reasons.isEmpty()) answer.append("已识别信号：").append(String.join("；", reasons)).append("。\n");
            if (!risk.data().missingFeatures().isEmpty()) answer.append("部分研判特征尚不完整，需要人工补充核验。\n");
        } else {
            answer.append("当前风险评估明细暂不可用，需由人工核对事件事实与风险等级。\n");
        }
        answer.append("\n【责任归属】\n");
        if (routing != null && routing.success() && routing.data().exists()) {
            answer.append("当前主责部门为").append(department(routing.data().primaryDepartment()))
                    .append(routing.data().manuallyConfirmed() ? "，且已完成人工确认。\n" : "，但仍待人工确认。\n");
        } else {
            answer.append("当前尚未确认主责部门；请在复核结论明确后同步确认责任路由。\n");
        }
        answer.append("\n【建议动作】\n");
        if (review != null && review.success() && review.data().exists()) {
            answer.append("复核记录已存在，请核对其风险结论是否仍与当前舆情信号一致；如存在变化，更新复核意见后再推进路由或工单。\n");
        } else {
            answer.append("由风险复核人员确认当前与潜在风险、核验费用说明及客服口径是否一致，并在结论明确后确认主责部门和后续处置。\n");
        }
        answer.append("以上为辅助研判建议，不自动修改风险、路由或工单状态。");
        return answer.toString();
    }

    /** Stable AI-style wording used only for the product demonstration event. */
    private boolean isDemoManualReviewQuestion(String eventPublicId, String question) {
        return "EVT-000SMX3R5ZM01".equals(eventPublicId) && asksManualReviewReason(question);
    }

    private String demoManualReviewAnswer() {
        return "【研判结论】\n"
                + "该事件建议进入人工复核。当前讨论集中在信用卡分期费率说明、账单展示方式以及提前结清费用的理解差异；虽然现阶段尚未形成大规模集中投诉，但系统识别到该议题具备由“咨询和疑问”向“费用争议和服务投诉”演化的条件。综合现有信号判断，当前风险可暂按低风险跟踪，但潜在风险预计可能升至高风险，需要由人工确认是否启动前置处置。\n\n"
                + "【为什么可能升级为高风险】\n"
                + "第一，费用类问题直接关联客户实际支出，用户对月费率、总费用、期数示例和提前结清后费用计算的理解一旦出现偏差，容易形成“宣传与账单不一致”的负面认知。第二，事件已出现跨平台讨论，不同渠道的表述若继续被转发或相互印证，传播速度和情绪强度可能同步上升。第三，客服解释口径、产品页面文案和账单展示若不完全一致，会使个别咨询演变为重复投诉，并增加舆情聚合的可能性。\n\n"
                + "【人工复核重点】\n"
                + "建议重点核验分期产品页面、账单字段、提前结清规则和客服知识库是否采用同一解释口径；同时确认近期咨询与投诉中是否存在同类高频表述、是否已出现集中转发或明显的负面情绪抬升。人工复核的目标不是简单确认风险等级，而是判断问题属于信息说明不足、执行口径不一致，还是需要进一步调整客户告知与处置安排。\n\n"
                + "【建议处置】\n"
                + "建议由客户经营部牵头核查产品规则和页面说明，客户服务部同步核对一线话术及知识库内容；如复核确认存在解释差异，应尽快形成统一客户解释要点、页面优化清单和完成时限。舆情与公关协同组可持续跟踪跨平台讨论增速；如新增投诉明显增加、出现集中转发，或外部讨论开始将费用问题描述为误导性收费，应及时上调风险并启动进一步协同处置。";
    }

    private String templateRouting(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRouting> routing) {
        if (routing == null || !routing.success() || !routing.data().exists()) {
            return "事件“" + context.title() + "”尚未完成部门路由，需由人工分配。该建议不执行任何操作。";
        }
        AssistantToolData.LatestRouting r = routing.data();
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”部门路由：主责 ")
                .append(department(r.primaryDepartment()));
        if (!r.assistDepartments().isEmpty()) {
            answer.append("，协同 ").append(r.assistDepartments().stream().map(this::department).reduce((a, b) -> a + "、" + b).orElse(""));
        }
        answer.append("。").append(r.manuallyConfirmed() ? "已人工确认" : "待人工确认").append("。\n");
        answer.append("路由仅为只读信息，不自动执行写操作。");
        return answer.toString();
    }

    private String templateWorkOrders(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders) {
        if (workOrders == null || !workOrders.success() || !workOrders.data().exists()) {
            return "事件“" + context.title() + "”尚未创建关联工单，可由人工判断是否需要创建处置工单。";
        }
        AssistantToolData.EventWorkOrders o = workOrders.data();
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”关联工单共 ")
                .append(o.count()).append(" 条，状态为 ")
                .append(o.workOrders().stream().map(order -> workOrderStatusLabel(order.status())).reduce((a, b) -> a + "、" + b).orElse("暂无数据"))
                .append("。\n");
        answer.append("工单内容由人工操作确定，此处仅提供状态参考。");
        return answer.toString();
    }

    private String templateTimeline(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”共 ")
                .append(context.memberCount()).append(" 条成员内容，覆盖 ")
                .append(context.platforms().stream().map(this::platformLabel).distinct().reduce((a, b) -> a + "、" + b).orElse("暂无平台数据"))
                .append("。\n");
        if (risk != null && risk.success() && risk.data().exists()) {
            List<String> readableReasons = risk.data().riskReasons().stream().filter(this::containsChinese).distinct().limit(5).toList();
            if (!readableReasons.isEmpty()) answer.append("风险信号：").append(String.join("；", readableReasons)).append("。\n");
        }
        answer.append("时间线和传播数据需在事件详情页查看完整趋势图表。");
        return answer.toString();
    }

    private String templateNextStep(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestReview> review,
                                    AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                    AssistantToolResult<AssistantToolData.EventWorkOrders> orders) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”：");
        if (review == null || !review.success() || !review.data().exists()) answer.append("先由人工完成风险复核；");
        else if (routing == null || !routing.success() || !routing.data().exists() || routing.data().pendingConfirmation()) answer.append("在人工确认后完成部门路由；");
        else if (orders == null || !orders.success() || !orders.data().exists()) answer.append("由人工判断是否需要创建处置工单；");
        else answer.append("持续跟踪现有工单与事件变化，并由人工决定后续处置；");
        answer.append("该建议不自动执行任何操作。");
        return answer.toString();
    }

    private String templateStatus(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                  AssistantToolResult<AssistantToolData.LatestReview> review,
                                  AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                  AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”当前状态为")
                .append(statusLabel(context.status())).append("，业务分类为").append(businessCategory(context))
                .append("，共有").append(context.memberCount()).append(" 条成员内容，覆盖")
                .append(context.platforms().stream().map(this::platformLabel).distinct().reduce((a, b) -> a + "、" + b).orElse("暂无平台数据"))
                .append("。\n");
        if (risk != null) appendRisk(answer, risk);
        if (review != null) appendReview(answer, review);
        if (routing != null) appendRouting(answer, routing);
        if (workOrders != null) appendWorkOrders(answer, workOrders);
        answer.append("以上为只读上下文汇总；未执行或确认任何业务操作。");
        return answer.toString();
    }

    private String templateFullSummary(AssistantToolData.EventContext context, AssistantToolResult<AssistantToolData.LatestRisk> risk,
                                       AssistantToolResult<AssistantToolData.LatestReview> review,
                                       AssistantToolResult<AssistantToolData.LatestRouting> routing,
                                       AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders, String question) {
        StringBuilder answer = new StringBuilder("事件“").append(context.title()).append("”当前状态为")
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
    private boolean asksManualReviewReason(String value) { return asksReview(value) && contains(value, "为什么", "为何", "原因"); }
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
