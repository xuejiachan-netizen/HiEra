package com.hiera.ledger;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory reference implementation of {@link Ledger}. Suited to tests and local runs;
 * production uses a PostgreSQL-backed, partitioned implementation with the same contract.
 */
public class InMemoryLedger implements Ledger {

    private final ConcurrentSkipListMap<Long, LedgerEvent> events = new ConcurrentSkipListMap<>();
    private final AtomicLong sequence = new AtomicLong();
    private final Clock clock;
    private final String genesisHash;

    public InMemoryLedger(Clock clock) {
        this.clock = clock;
        this.genesisHash = "0".repeat(64);
    }

    @Override
    public synchronized LedgerEvent append(String paymentId, String tenantId, LedgerEventType type,
                                           Map<String, String> attributes) {
        long next = sequence.incrementAndGet();
        String previousHash = Optional.ofNullable(events.lastEntry())
                .map(entry -> entry.getValue().hash())
                .orElse(genesisHash);
        LedgerEvent event = LedgerEvent.create(next, paymentId, tenantId, type, clock.instant(),
                attributes, previousHash);
        events.put(next, event);
        return event;
    }

    @Override
    public List<LedgerEvent> eventsFor(String paymentId) {
        List<LedgerEvent> result = new ArrayList<>();
        for (LedgerEvent event : events.values()) {
            if (event.paymentId().equals(paymentId)) {
                result.add(event);
            }
        }
        return result;
    }

    @Override
    public Optional<LedgerEvent> lastEvent() {
        return Optional.ofNullable(events.lastEntry()).map(Map.Entry::getValue);
    }

    @Override
    public boolean verifyChain() {
        String previous = genesisHash;
        for (LedgerEvent event : events.values()) {
            if (!event.isIntact() || !event.previousHash().equals(previous)) {
                return false;
            }
            previous = event.hash();
        }
        return true;
    }
}
