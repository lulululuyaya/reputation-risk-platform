package com.sunflower.reputationrisk.analysis.agent.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.AgentOutputValidator;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResponseParser;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.analysis.agent.AnalysisPromptBuilder;
import com.sunflower.reputationrisk.analysis.agent.ModelBackedAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResponseParserTest;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.http.HttpClient;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Opt-in provider smoke test. It is deliberately disabled in ordinary builds and contains no
 * credential or provider-specific endpoint. Enable only with RUN_MODEL_GATEWAY_INTEGRATION_TESTS.
 */
@Tag("model-integration")
@EnabledIfEnvironmentVariable(named = "RUN_MODEL_GATEWAY_INTEGRATION_TESTS", matches = "true")
class HttpModelGatewayProviderIntegrationTest {

    @Test
    void invokesTheConfiguredOpenAiCompatibleProvider() {
        AnalysisAgentHttpProperties properties = new AnalysisAgentHttpProperties();
        properties.setEnabled(true);
        properties.setBaseUrl(required("MODEL_BASE_URL"));
        properties.setPath(System.getenv().getOrDefault("MODEL_PATH", "/chat/completions"));
        properties.setModel(required("MODEL_NAME"));
        properties.setConnectTimeout(Duration.ofSeconds(10));
        properties.setReadTimeout(Duration.ofSeconds(90));
        properties.setApiKeyEnv("MODEL_API_KEY");

        HttpModelGateway gateway = new HttpModelGateway(properties, new ObjectMapper(),
                System::getenv, HttpClient.newBuilder().connectTimeout(properties.getConnectTimeout())
                .version(properties.getHttpVersion()).build());
        AgentOutputValidator validator = new AgentOutputValidator();
        ModelBackedAnalysisAgent agent = new ModelBackedAnalysisAgent(gateway,
                new AnalysisPromptBuilder(new ObjectMapper()),
                new AnalysisAgentResponseParser(new ObjectMapper(), validator), validator, properties);
        AnalysisAgentResult response = agent.analyze(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(response.fallbackReason()).isNull();
        assertThat(response.modelName()).isNotBlank();
        assertThat(response.rawModelOutput()).isNotBlank();
    }

    private String required(String name) {
        String value = System.getenv(name);
        assertThat(value).as("required environment variable %s", name).isNotBlank();
        return value;
    }
}
