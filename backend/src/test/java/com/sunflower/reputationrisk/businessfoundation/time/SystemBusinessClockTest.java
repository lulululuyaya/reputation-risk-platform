package com.sunflower.reputationrisk.businessfoundation.time;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class SystemBusinessClockTest {

    @Test
    void returnsTimeFromInjectedSystemClock() {
        ZoneId zone = ZoneId.of("Asia/Shanghai");
        SystemBusinessClock businessClock = new SystemBusinessClock(Clock.fixed(Instant.parse("2026-07-21T02:00:00Z"), zone));

        assertThat(businessClock.now()).isEqualTo(LocalDateTime.of(2026, 7, 21, 10, 0));
    }
}
