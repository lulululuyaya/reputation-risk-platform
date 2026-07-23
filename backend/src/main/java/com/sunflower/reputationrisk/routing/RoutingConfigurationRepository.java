package com.sunflower.reputationrisk.routing;

import java.time.LocalDateTime;
import java.util.Optional;

/** Read-only M5-A configuration boundary; no event/routing record is persisted here. */
public interface RoutingConfigurationRepository { Optional<RoutingConfiguration> findActiveAt(LocalDateTime effectiveAt); }
