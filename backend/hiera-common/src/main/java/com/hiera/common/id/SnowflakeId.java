package com.hiera.common.id;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/** Monotonic 64-bit ID generator with a simple injectable clock. */
public final class SnowflakeId {

    private static final long EPOCH = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
    private static final long WORKER_BITS = 10;
    private static final long SEQUENCE_BITS = 12;
    private static final long MAX_SEQUENCE = (1L << SEQUENCE_BITS) - 1;
    private static final long WORKER_SHIFT = SEQUENCE_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_BITS;

    private final long workerId;
    private final java.time.Clock clock;
    private long lastMillis = -1L;
    private long sequence = 0L;
    private final AtomicInteger spinGuard = new AtomicInteger();

    public SnowflakeId(long workerId, java.time.Clock clock) {
        if (workerId < 0 || workerId > ((1L << WORKER_BITS) - 1)) {
            throw new IllegalArgumentException("workerId must be in [0, 1023]");
        }
        this.workerId = workerId;
        this.clock = clock;
    }

    public synchronized long next() {
        long now = clock.millis();
        if (now < lastMillis) {
            throw new IllegalStateException("Clock moved backwards");
        }
        if (now == lastMillis) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                while (now <= lastMillis) {
                    now = clock.millis();
                    if (spinGuard.incrementAndGet() > 1000) {
                        throw new IllegalStateException("Sequence exhausted");
                    }
                }
            }
        } else {
            sequence = 0;
        }
        lastMillis = now;
        spinGuard.set(0);
        return ((now - EPOCH) << TIMESTAMP_SHIFT) | (workerId << WORKER_SHIFT) | sequence;
    }

    public String nextString() {
        return Long.toString(next());
    }
}
