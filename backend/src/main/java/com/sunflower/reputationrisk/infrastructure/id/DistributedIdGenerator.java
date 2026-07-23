package com.sunflower.reputationrisk.infrastructure.id;

import java.time.Clock;
import java.time.Instant;

/**
 * Thread-safe, positive 63-bit Snowflake generator.
 *
 * <p>The layout is 41 bits millisecond offset, 10 bits worker id and 12 bits
 * sequence.  Worker 1023 is reserved for deterministic offline mock batches;
 * application nodes must use worker ids 0 through 1022.</p>
 */
public final class DistributedIdGenerator {
    public static final Instant EPOCH = Instant.parse("2026-01-01T00:00:00Z");
    public static final int MOCK_WORKER_ID = 1023;
    public static final int MAX_APPLICATION_WORKER_ID = 1022;
    private static final long MAX_SEQUENCE = (1L << 12) - 1;
    private static final long MAX_WORKER_ID = (1L << 10) - 1;
    private static final long MAX_ROLLBACK_MILLIS = 5_000L;

    private final int workerId;
    private final Clock clock;
    private long lastTimestamp = -1L;
    private long sequence;

    public DistributedIdGenerator(int workerId) {
        this(workerId, Clock.systemUTC());
    }

    DistributedIdGenerator(int workerId, Clock clock) {
        if (workerId < 0 || workerId > MAX_WORKER_ID || workerId == MOCK_WORKER_ID) {
            throw new IllegalArgumentException("Application worker id must be between 0 and " + MAX_APPLICATION_WORKER_ID);
        }
        this.workerId = workerId;
        this.clock = clock;
    }

    public synchronized long nextId() {
        long timestamp = nowOffset();
        if (timestamp < lastTimestamp) {
            long rollback = lastTimestamp - timestamp;
            if (rollback > MAX_ROLLBACK_MILLIS) {
                throw new DistributedIdUnavailableException("System clock moved backwards by " + rollback + "ms");
            }
            timestamp = waitUntil(lastTimestamp);
        }
        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) timestamp = waitUntil(lastTimestamp + 1);
        } else {
            sequence = 0;
        }
        lastTimestamp = timestamp;
        return (timestamp << 22) | ((long) workerId << 12) | sequence;
    }

    private long waitUntil(long target) {
        long timestamp = nowOffset();
        while (timestamp < target) {
            Thread.onSpinWait();
            timestamp = nowOffset();
        }
        return timestamp;
    }

    private long nowOffset() {
        long offset = clock.millis() - EPOCH.toEpochMilli();
        if (offset < 0) throw new DistributedIdUnavailableException("System clock is earlier than the global ID epoch");
        return offset;
    }
}
