package com.sunflower.reputationrisk.assistant.api;

import com.sunflower.reputationrisk.assistant.AssistantAccessDeniedException;
import com.sunflower.reputationrisk.assistant.AssistantChatService;
import com.sunflower.reputationrisk.event.api.EventNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AssistantChatControllerTest {
    private static final String EVENT_ID = "EVT-01J0000000000";

    @Test
    void returnsFrozenSuccessContractAndMapsValidationAndAccessFailures() throws Exception {
        AssistantChatService service = mock(AssistantChatService.class);
        when(service.chat(any(), any())).thenReturn(new AssistantChatResponse("模板回答", AssistantAnswerMode.TEMPLATE_FALLBACK,
                List.of(new AssistantReference(AssistantReferenceType.EVENT, EVENT_ID, "事件", "摘要")),
                List.of(new AssistantWarning(AssistantWarningCode.TEMPLATE_FALLBACK, AssistantWarningLevel.INFO, "模板")),
                List.of(AssistantTool.GET_EVENT_CONTEXT), List.of(), List.of("快捷问题"),
                List.of(new AssistantSuggestedAction(AssistantSuggestedActionCode.VIEW_EVENT_DETAIL, "查看事件", "只读", AssistantPageType.EVENT_DETAIL, EVENT_ID, true))));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AssistantChatController(service))
                .setControllerAdvice(new AssistantChatExceptionHandler()).build();

        mvc.perform(post("/api/v1/assistant/chat").contentType("application/json")
                        .content("{\"pageType\":\"EVENT_DETAIL\",\"resourcePublicId\":\"" + EVENT_ID + "\",\"question\":\"风险如何\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answer").value("模板回答"))
                .andExpect(jsonPath("$.data.answerMode").value("TEMPLATE_FALLBACK"))
                .andExpect(jsonPath("$.data.references[0].resourcePublicId").value(EVENT_ID))
                .andExpect(jsonPath("$.data.usedTools[0]").value("get_event_context"))
                .andExpect(jsonPath("$.data.suggestedActions[0].requiresHumanConfirmation").value(true));

        mvc.perform(post("/api/v1/assistant/chat").contentType("application/json")
                        .content("{\"pageType\":\"UNKNOWN\",\"resourcePublicId\":\"\",\"question\":\"测试\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        when(service.chat(any(), any())).thenThrow(new AssistantAccessDeniedException("out of scope"));
        mvc.perform(post("/api/v1/assistant/chat").contentType("application/json")
                        .content("{\"pageType\":\"EVENT_DETAIL\",\"resourcePublicId\":\"" + EVENT_ID + "\",\"question\":\"测试\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        doThrow(new EventNotFoundException(EVENT_ID)).when(service).chat(any(), any());
        mvc.perform(post("/api/v1/assistant/chat").contentType("application/json")
                        .content("{\"pageType\":\"EVENT_DETAIL\",\"resourcePublicId\":\"" + EVENT_ID + "\",\"question\":\"测试\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("助手上下文资源不存在。"));
    }
}
