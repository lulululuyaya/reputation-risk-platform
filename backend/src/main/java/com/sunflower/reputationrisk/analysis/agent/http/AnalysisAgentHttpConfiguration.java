package com.sunflower.reputationrisk.analysis.agent.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.AgentOutputValidator;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResponseParser;
import com.sunflower.reputationrisk.analysis.agent.AnalysisPromptBuilder;
import com.sunflower.reputationrisk.analysis.agent.FallbackAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.ModelBackedAnalysisAgent;
import com.sunflower.reputationrisk.analysis.agent.gateway.HttpModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelApiKeyResolver;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Conditional wiring keeps external I/O impossible under normal profiles. Exactly one
 * {@link AnalysisAgent} is exposed: local fallback by default, or the opted-in model-backed agent.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AnalysisAgentHttpProperties.class)
public class AnalysisAgentHttpConfiguration {

    @Bean
    @ConditionalOnMissingBean
    AgentOutputValidator agentOutputValidator() {
        return new AgentOutputValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    AnalysisPromptBuilder analysisPromptBuilder(ObjectMapper objectMapper) {
        return new AnalysisPromptBuilder(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    AnalysisAgentResponseParser analysisAgentResponseParser(ObjectMapper objectMapper, AgentOutputValidator validator) {
        return new AnalysisAgentResponseParser(objectMapper, validator);
    }

    @Bean
    @ConditionalOnProperty(prefix = "analysis.agent.http", name = "enabled", havingValue = "false", matchIfMissing = true)
    @ConditionalOnMissingBean(AnalysisAgent.class)
    AnalysisAgent fallbackAnalysisAgent(AgentOutputValidator validator) {
        return new FallbackAnalysisAgent(validator, "外部模型 Agent 已禁用（AGENT_DISABLED），已降级为人工复核。");
    }

    @Bean
    @ConditionalOnProperty(prefix = "analysis.agent.http", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(ModelApiKeyResolver.class)
    ModelApiKeyResolver modelApiKeyResolver(Environment environment) {
        // Spring Environment covers both real OS variables and explicitly imported local property files.
        return environment::getProperty;
    }

    @Bean
    @ConditionalOnProperty(prefix = "analysis.agent.http", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(ModelGateway.class)
    ModelGateway httpModelGateway(
            AnalysisAgentHttpProperties properties,
            ObjectMapper objectMapper,
            ModelApiKeyResolver apiKeyResolver
    ) {
        properties.validateEnabledConfiguration();
        return new HttpModelGateway(properties, objectMapper, apiKeyResolver,
                HttpModelGateway.defaultHttpClient(properties.getConnectTimeout(), properties.getHttpVersion()));
    }

    @Bean
    @ConditionalOnProperty(prefix = "analysis.agent.http", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(AnalysisAgent.class)
    AnalysisAgent modelBackedAnalysisAgent(
            ModelGateway modelGateway,
            AnalysisPromptBuilder promptBuilder,
            AnalysisAgentResponseParser responseParser,
            AgentOutputValidator validator,
            AnalysisAgentHttpProperties properties
    ) {
        return new ModelBackedAnalysisAgent(modelGateway, promptBuilder, responseParser, validator, properties);
    }
}
