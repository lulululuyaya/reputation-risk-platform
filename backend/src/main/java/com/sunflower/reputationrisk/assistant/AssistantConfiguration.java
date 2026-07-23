package com.sunflower.reputationrisk.assistant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.ObjectProvider;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;

/** Local MVP wiring deliberately contains no model gateway or write-capable collaborator. */
@Configuration(proxyBeanMethods = false)
@Profile({"local", "mock-local"})
@EnableConfigurationProperties(AssistantProperties.class)
class AssistantConfiguration {

    @Bean
    @ConditionalOnMissingBean
    AssistantResourceAccessChecker assistantResourceAccessChecker(ObjectProvider<LocalAuthorizationPolicy> access) {
        LocalAuthorizationPolicy policy = access.getIfAvailable();
        // mock-local has no JWT or database authorization service; its MSW contract remains unrestricted here.
        return policy == null ? (pageType, resourcePublicId, user) -> { }
                : new PolicyBackedAssistantResourceAccessChecker(policy);
    }

    @Bean
    @ConditionalOnMissingBean
    AssistantModelGatewayProvider assistantModelGatewayProvider(ObjectProvider<ModelGateway> modelGateway) {
        return modelGateway::getIfAvailable;
    }
}
