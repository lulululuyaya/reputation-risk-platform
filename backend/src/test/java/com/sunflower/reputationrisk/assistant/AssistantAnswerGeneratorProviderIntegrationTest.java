package com.sunflower.reputationrisk.assistant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.EnvironmentModelApiKeyResolver;
import com.sunflower.reputationrisk.analysis.agent.gateway.HttpModelGateway;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;
import com.sunflower.reputationrisk.assistant.api.AssistantTool;
import com.sunflower.reputationrisk.assistant.api.AssistantToolData;
import com.sunflower.reputationrisk.assistant.api.AssistantToolResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Opt-in smoke test for the complete assistant prompt and provider response contract. */
@Tag("model-integration")
@EnabledIfEnvironmentVariable(named = "RUN_MODEL_GATEWAY_INTEGRATION_TESTS", matches = "true")
class AssistantAnswerGeneratorProviderIntegrationTest {
    @Test
    void generatesAValidatedAssistantAnswerFromReadOnlyEventContext() {
        AnalysisAgentHttpProperties gatewayProperties = new AnalysisAgentHttpProperties();
        gatewayProperties.setEnabled(true);
        gatewayProperties.setBaseUrl(required("MODEL_BASE_URL"));
        gatewayProperties.setPath(System.getenv().getOrDefault("MODEL_PATH", "/chat/completions"));
        gatewayProperties.setModel(required("MODEL_NAME"));
        gatewayProperties.setConnectTimeout(Duration.ofSeconds(10));
        gatewayProperties.setReadTimeout(Duration.ofSeconds(90));
        gatewayProperties.setApiKeyEnv("MODEL_API_KEY");
        var gateway = new HttpModelGateway(gatewayProperties, new ObjectMapper(), new EnvironmentModelApiKeyResolver(),
                HttpClient.newBuilder().connectTimeout(gatewayProperties.getConnectTimeout()).build());
        AssistantProperties assistantProperties = new AssistantProperties();
        assistantProperties.setModelEnabled(true);
        var generator = new AssistantAnswerGenerator(assistantProperties, () -> gateway, new ObjectMapper());
        var context = new AssistantToolResult<>(AssistantTool.GET_EVENT_CONTEXT, true, 1,
                "EVT-0215NY607ZWV5", null, new AssistantToolData.EventContext("EVT-0215NY607ZWV5",
                "白金卡年费未充分告知争议", "用户质疑年费告知是否充分。", "NEW", "信用卡年费", "信用卡年费",
                "ISSUE_01", "MEDIUM", "MEDIUM", null, 5, List.of("DOUYIN", "ZHIHU"), null, List.of()));

        AssistantAnswerGenerator.Result result = generator.generate("这个事件目前是什么状态？", List.of(context));

        assertThat(result.failureType()).isNull();
        assertThat(result.answer()).isNotBlank().contains("新建").doesNotContain("NEW", "ISSUE_01", "MEDIUM");
    }

    private String required(String name) {
        String value = System.getenv(name);
        assertThat(value).as("required environment variable %s", name).isNotBlank();
        return value;
    }
}
