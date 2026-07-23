package com.sunflower.reputationrisk.routing;

import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** One-shot application service. It neither changes event state nor creates a routing record. */
@Service
@Profile({"local", "mock-local"})
public final class EventRoutingService {
    private final RoutingConfigurationRepository repository; private final RoutingRuleEngine engine; private final BusinessClock clock;
    public EventRoutingService(RoutingConfigurationRepository repository, RoutingRuleEngine engine, BusinessClock clock) { this.repository=repository;this.engine=engine;this.clock=clock; }
    public EventRoutingResult route(EventRoutingInput input) {
        return repository.findActiveAt(clock.now()).map(configuration->engine.route(input,configuration))
                .orElseGet(()->new EventRoutingResult(null,java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(new RouteReason("ROUTING_CONFIGURATION_UNAVAILABLE",null,"没有生效的路由配置")),true,"UNAVAILABLE",new RoutingInputFingerprintCalculator().calculate(input,"UNAVAILABLE")));
    }
}
