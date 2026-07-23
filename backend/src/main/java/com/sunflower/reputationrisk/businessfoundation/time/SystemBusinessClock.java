package com.sunflower.reputationrisk.businessfoundation.time;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

@Component
public class SystemBusinessClock implements BusinessClock {
    private final Clock clock;

    public SystemBusinessClock() {
        this(Clock.systemDefaultZone());
    }

    public SystemBusinessClock(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
