package com.hiera.ledger;

import java.util.List;
import java.util.Optional;

/** Append-only ledger. Implementations must be durable and thread-safe. */
public interface Ledger {

    LedgerEvent append(String paymentId, String tenantId, LedgerEventType type,
                       java.util.Map<String, String> attributes);

    List<LedgerEvent> eventsFor(String paymentId);

    Optional<LedgerEvent> lastEvent();

    /** Replays the whole chain and verifies every hash link. */
    boolean verifyChain();
}
