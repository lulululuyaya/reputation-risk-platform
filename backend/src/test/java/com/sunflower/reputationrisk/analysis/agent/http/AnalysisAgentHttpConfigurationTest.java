package com.sunflower.reputationrisk.analysis.agent.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.FallbackAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.ModelBackedAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisAgentHttpConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(AnalysisAgentHttpConfiguration.class)
            .withBean(ObjectMapper.class, ObjectMapper::new);

    @Test
    void disabledByDefaultExposesOnlyFallbackAndNoExternalGateway() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(AnalysisAgent.class);
            assertThat(context.getBean(AnalysisAgent.class)).isInstanceOf(FallbackAnalysisAgent.class);
            assertThat(context).doesNotHaveBean(ModelGateway.class);
        });
    }

    @Test
    void enabledModeRejectsIncompleteConfigurationAtStartup() {
        contextRunner.withPropertyValues("analysis.agent.http.enabled=true")
                .run(context -> assertThat(context.getStartupFailure()).isNotNull());
    }

    @Test
    void enabledModeHasOnlyTheModelBackedAgentWhenConfigured() {
        contextRunner.withPropertyValues(
                        "analysis.agent.http.enabled=true",
                        "analysis.agent.http.base-url=http://127.0.0.1:18080/v1",
                        "analysis.agent.http.path=/chat/completions",
                        "analysis.agent.http.model=explicit-test-model",
                        "analysis.agent.http.api-key-env=TEST_MODEL_KEY",
                        "TEST_MODEL_KEY=test-only-key")
                .run(context -> {
                    assertThat(context.getStartupFailure()).isNull();
                    assertThat(context).hasSingleBean(AnalysisAgent.class);
                    assertThat(context.getBean(AnalysisAgent.class)).isInstanceOf(ModelBackedAnalysisAgent.class);
                    assertThat(context).hasSingleBean(ModelGateway.class);
                    assertThat(context.getBean(com.sunflower.reputationrisk.analysis.agent.gateway.ModelApiKeyResolver.class)
                            .resolve("TEST_MODEL_KEY")).isEqualTo("test-only-key");
                });
    }
}
