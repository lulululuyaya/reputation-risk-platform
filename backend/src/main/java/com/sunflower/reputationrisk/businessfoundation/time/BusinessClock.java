package com.sunflower.reputationrisk.businessfoundation.time;

import java.time.LocalDateTime;

/** Provides the current business time to domain services. */
public interface BusinessClock {
    LocalDateTime now();
}
