package com.sunflower.reputationrisk.routing;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Registers the M5 pure engine without giving it persistence or web concerns. */
@Configuration
@Profile({"local", "mock-local"})
public class RoutingSpringConfiguration {
    @Bean
    RoutingRuleEngine routingRuleEngine() { return new RoutingRuleEngine(); }
}
