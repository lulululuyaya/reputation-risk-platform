package com.sunflower.reputationrisk.assistant.api;

import com.sunflower.reputationrisk.assistant.AssistantChatService;
import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only assistant boundary. Suggestions in the response are never executed here. */
@RestController
@Profile({"local", "mock-local"})
@RequestMapping("/api/v1/assistant")
public class AssistantChatController {
    private final AssistantChatService service;

    public AssistantChatController(AssistantChatService service) {
        this.service = service;
    }

    @PostMapping("/chat")
    public ApiSuccessResponse<AssistantChatResponse> chat(@Valid @RequestBody AssistantChatRequest request,
                                                           HttpServletRequest servletRequest) {
        return ApiSuccessResponse.ok(service.chat(request, LocalAuthContext.current(servletRequest)));
    }
}
