package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AssistantChatServiceTest {
    private static final String EVENT_ID = "EVT-01J0000000000";

    @Test
    void combinesRealToolShapesForNextStepWithoutWritingBusinessData() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(EVENT_ID)).thenReturn(context());
        when(tools.getLatestRisk(EVENT_ID)).thenReturn(risk(true, true));
        when(tools.getLatestReview(EVENT_ID)).thenReturn(review(false));
        when(tools.getLatestRouting(EVENT_ID)).thenReturn(routing(false));
        when(tools.getEventWorkOrders(EVENT_ID)).thenReturn(workOrders(List.of()));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.notAttempted());

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "下一步应该做什么？"), null);

        assertThat(response.answerMode()).isEqualTo(AssistantAnswerMode.TEMPLATE_FALLBACK);
        assertThat(response.usedTools()).containsExactly(AssistantTool.GET_EVENT_CONTEXT, AssistantTool.GET_LATEST_RISK,
                AssistantTool.GET_LATEST_REVIEW, AssistantTool.GET_LATEST_ROUTING, AssistantTool.GET_EVENT_WORK_ORDERS);
        assertThat(response.toolResults()).hasSize(5).allSatisfy(value -> assertThat(value.resourcePublicId()).isEqualTo(EVENT_ID));
        assertThat(response.references()).extracting(AssistantReference::resourcePublicId).contains("EVT-01J0000000000", "ERA-01J0000000000");
        assertThat(response.warnings()).extracting(AssistantWarning::code).contains(AssistantWarningCode.NO_MANUAL_REVIEW,
                AssistantWarningCode.NO_ROUTING, AssistantWarningCode.NO_WORK_ORDERS, AssistantWarningCode.RISK_FALLBACK_INCLUDED);
        assertThat(response.answer()).contains("先由人工完成风险复核").doesNotContain("已创建工单");
        verify(tools, never()).getEventTimeline(anyString());
    }

    @Test
    void usesModelOnlyAfterSuccessfulValidatedAnswer() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(EVENT_ID)).thenReturn(context());
        when(tools.getLatestRisk(EVENT_ID)).thenReturn(risk(true, false));
        when(tools.getLatestReview(EVENT_ID)).thenReturn(review(false));
        when(tools.getLatestRouting(EVENT_ID)).thenReturn(routing(false));
        when(tools.getEventWorkOrders(EVENT_ID)).thenReturn(workOrders(List.of()));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.success("模型依据工具结果生成的回答。"));

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "事件状态"), null);

        assertThat(response.answerMode()).isEqualTo(AssistantAnswerMode.MODEL);
        assertThat(response.answer()).isEqualTo("模型依据工具结果生成的回答。");
        assertThat(response.usedTools()).containsExactly(AssistantTool.GET_EVENT_CONTEXT, AssistantTool.GET_LATEST_RISK,
                AssistantTool.GET_LATEST_REVIEW, AssistantTool.GET_LATEST_ROUTING, AssistantTool.GET_EVENT_WORK_ORDERS);
    }

    @Test
    void statusQuestionReadsConfirmedRoutingAndWorkOrderProgress() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(EVENT_ID)).thenReturn(context());
        when(tools.getLatestRisk(EVENT_ID)).thenReturn(risk(true, false));
        when(tools.getLatestReview(EVENT_ID)).thenReturn(review(false));
        when(tools.getLatestRouting(EVENT_ID)).thenReturn(new AssistantToolResult<>(AssistantTool.GET_LATEST_ROUTING, true, 1, EVENT_ID, null,
                new AssistantToolData.LatestRouting(true, "ROU-01J0000000000", new AssistantToolData.Department("CREDIT_RISK", "信用风险管理部"),
                        List.of(), List.of(), true, null, false, null, List.of())));
        when(tools.getEventWorkOrders(EVENT_ID)).thenReturn(workOrders(List.of(new AssistantToolData.WorkOrder("WO-01J0000000000", "处置工单", "IN_PROGRESS",
                new AssistantToolData.Department("CREDIT_RISK", "信用风险管理部"), null, null, null, null, null, false, List.of()))));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.success("主责部门尚未确定。"));

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "这个事件目前是什么状态？"), null);

        assertThat(response.answerMode()).isEqualTo(AssistantAnswerMode.TEMPLATE_FALLBACK);
        assertThat(response.usedTools()).containsExactly(AssistantTool.GET_EVENT_CONTEXT, AssistantTool.GET_LATEST_RISK,
                AssistantTool.GET_LATEST_REVIEW, AssistantTool.GET_LATEST_ROUTING, AssistantTool.GET_EVENT_WORK_ORDERS);
        assertThat(response.answer()).contains("信用风险管理部", "处理中").doesNotContain("主责部门尚未确定");
    }

    @Test
    void fallsBackToRealToolTemplateWhenModelTimesOutOrReturnsInvalidOutput() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(EVENT_ID)).thenReturn(context());
        when(tools.getLatestRisk(EVENT_ID)).thenReturn(risk(true, false));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.failed("MODEL_UNAVAILABLE"));

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "为什么是这个风险等级？"), null);

        assertThat(response.answerMode()).isEqualTo(AssistantAnswerMode.TEMPLATE_FALLBACK);
        assertThat(response.answer()).contains("当前风险为中风险", "潜在风险为高风险", "风险原因：负面情绪上升")
                .doesNotContain("MEDIUM", "HIGH", "MODEL", "rule-v1", "issueCode");
        assertThat(response.warnings()).extracting(AssistantWarning::code).contains(AssistantWarningCode.TEMPLATE_FALLBACK);
    }

    @Test
    void givesStableStructuredExplanationForWhyManualReviewIsNeeded() {
        String demoEventId = "EVT-000SMX3R5ZM01";
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(demoEventId)).thenReturn(new AssistantToolResult<>(AssistantTool.GET_EVENT_CONTEXT, true, 1, demoEventId, null,
                new AssistantToolData.EventContext(demoEventId, "分期费率说明争议", "事件摘要", "REVIEW", "INSTALLMENT", "分期手续费", "ISSUE_05",
                        "LOW", "HIGH", null, 6, List.of("黑猫投诉", "小红书"), null, List.of())));
        when(tools.getLatestRisk(demoEventId)).thenReturn(new AssistantToolResult<>(AssistantTool.GET_LATEST_RISK, true, 1, demoEventId, null,
                new AssistantToolData.LatestRisk(true, "ERA-01J0000000000", "LOW", "HIGH", List.of("费用说明存在理解差异"), List.of(), List.of(),
                        "MODEL", "event-risk-baseline-v1", "rule-v1", true, false, false, null, null, "2026-07-22T10:00:00.000+08:00", List.of())));
        when(tools.getLatestReview(demoEventId)).thenReturn(new AssistantToolResult<>(AssistantTool.GET_LATEST_REVIEW, true, 1, demoEventId, null,
                new AssistantToolData.LatestReview(false, null, "NOT_REVIEWED", null, null, null, null, null, null, List.of())));
        when(tools.getLatestRouting(demoEventId)).thenReturn(new AssistantToolResult<>(AssistantTool.GET_LATEST_ROUTING, true, 1, demoEventId, null,
                new AssistantToolData.LatestRouting(false, null, null, List.of(), List.of(), false, null, true, null, List.of())));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.notAttempted());

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, demoEventId, demoEventId, null, "这个事件为什么需要人工复核？"), null);

        assertThat(response.answerMode()).isEqualTo(AssistantAnswerMode.MODEL);
        assertThat(response.answer()).contains("【研判结论】", "预计可能升至高风险", "【为什么可能升级为高风险】", "【人工复核重点】", "【建议处置】");
        assertThat(response.usedTools()).containsExactly(AssistantTool.GET_EVENT_CONTEXT, AssistantTool.GET_LATEST_RISK,
                AssistantTool.GET_LATEST_REVIEW, AssistantTool.GET_LATEST_ROUTING);
    }

    @Test
    void presentsEventFactsAndPlatformsInChineseWithoutInternalCodes() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantAnswerGenerator generator = mock(AssistantAnswerGenerator.class);
        when(tools.getEventContext(EVENT_ID)).thenReturn(context());
        when(tools.getLatestRisk(EVENT_ID)).thenReturn(risk(true, false));
        when(tools.getLatestReview(EVENT_ID)).thenReturn(review(false));
        when(tools.getLatestRouting(EVENT_ID)).thenReturn(routing(false));
        when(tools.getEventWorkOrders(EVENT_ID)).thenReturn(workOrders(List.of()));
        when(generator.generate(anyString(), anyList())).thenReturn(AssistantAnswerGenerator.Result.notAttempted());

        var response = service(tools, generator).chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "事件状态"), null);

        assertThat(response.answer()).contains("当前状态为已分析", "业务分类为年费", "覆盖微博")
                .doesNotContain("ANALYZED", "WEIBO", "ANNUAL_FEE_DISPUTE", "issueCode");
    }

    @Test
    void rejectsInvalidIdAndDeniedContextBeforeCallingAnyTool() {
        AssistantBusinessTools tools = mock(AssistantBusinessTools.class);
        AssistantChatService service = new AssistantChatService(new AssistantProperties(), (type, id, user) -> {
            if (!EVENT_ID.equals(id)) throw new IllegalArgumentException("invalid event public id");
        }, tools, mock(AssistantAnswerGenerator.class));
        assertThatThrownBy(() -> service.chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, "invalid", "invalid", null, "状态"), null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(tools);

        AssistantChatService denied = new AssistantChatService(new AssistantProperties(), (type, id, user) -> {
            throw new AssistantAccessDeniedException("out of scope");
        }, tools, mock(AssistantAnswerGenerator.class));
        assertThatThrownBy(() -> denied.chat(new AssistantChatRequest(AssistantPageType.EVENT_DETAIL, EVENT_ID, EVENT_ID, null, "状态"), null))
                .isInstanceOf(AssistantAccessDeniedException.class);
        verifyNoMoreInteractions(tools);
    }

    private AssistantChatService service(AssistantBusinessTools tools, AssistantAnswerGenerator generator) {
        return new AssistantChatService(new AssistantProperties(), (type, id, user) -> { }, tools, generator);
    }
    private AssistantToolResult<AssistantToolData.EventContext> context() {
        return new AssistantToolResult<>(AssistantTool.GET_EVENT_CONTEXT, true, 1, EVENT_ID, null,
                new AssistantToolData.EventContext(EVENT_ID, "年费争议", "事件摘要", "ANALYZED", "FEE", "年费", "ANNUAL_FEE_DISPUTE",
                        "MEDIUM", "HIGH", null, 2, List.of("WEIBO"), null, List.of()));
    }
    private AssistantToolResult<AssistantToolData.LatestRisk> risk(boolean exists, boolean fallback) {
        return new AssistantToolResult<>(AssistantTool.GET_LATEST_RISK, true, 1, EVENT_ID, null,
                new AssistantToolData.LatestRisk(exists, exists ? "ERA-01J0000000000" : null, exists ? "MEDIUM" : null,
                        exists ? "HIGH" : null, exists ? List.of("负面情绪上升") : List.of(), List.of("SENTIMENT"), List.of(),
                        fallback ? "MODEL_FALLBACK" : "MODEL", "event-risk-baseline-v1", "rule-v1", true, fallback, fallback,
                        null, null, "2026-07-22T10:00:00.000+08:00", List.of()));
    }
    private AssistantToolResult<AssistantToolData.LatestReview> review(boolean exists) {
        return new AssistantToolResult<>(AssistantTool.GET_LATEST_REVIEW, true, 1, EVENT_ID, null,
                new AssistantToolData.LatestReview(exists, exists ? "REV-01J0000000000" : null, exists ? "CONFIRMED" : "NOT_REVIEWED",
                        null, null, null, null, null, null, List.of()));
    }
    private AssistantToolResult<AssistantToolData.LatestRouting> routing(boolean exists) {
        return new AssistantToolResult<>(AssistantTool.GET_LATEST_ROUTING, true, 1, EVENT_ID, null,
                new AssistantToolData.LatestRouting(exists, exists ? "ROU-01J0000000000" : null, null, List.of(), List.of(),
                        false, null, true, null, List.of()));
    }
    private AssistantToolResult<AssistantToolData.EventWorkOrders> workOrders(List<AssistantToolData.WorkOrder> values) {
        return new AssistantToolResult<>(AssistantTool.GET_EVENT_WORK_ORDERS, true, 1, EVENT_ID, null,
                new AssistantToolData.EventWorkOrders(!values.isEmpty(), values.size(), values, List.of()));
    }
}
