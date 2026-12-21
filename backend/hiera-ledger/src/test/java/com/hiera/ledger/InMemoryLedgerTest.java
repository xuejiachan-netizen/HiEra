package com.hiera.ledger;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryLedgerTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void chainIsIntactAfterAppends() {
        Ledger ledger = new InMemoryLedger(clock);
        ledger.append("p-1", "demo", LedgerEventType.MANDATE_VERIFIED, Map.of("mandateId", "m-1"));
        ledger.append("p-1", "demo", LedgerEventType.PAYMENT_SETTLED, Map.of("reference", "x402-abc"));

        assertThat(ledger.verifyChain()).isTrue();
        assertThat(ledger.eventsFor("p-1")).hasSize(2);
    }

    @Test
    void tamperedEventIsDetected() {
        InMemoryLedger ledger = new InMemoryLedger(clock);
        LedgerEvent event = ledger.append("p-1", "demo", LedgerEventType.POLICY_EVALUATED, Map.of("outcome", "ALLOW"));

        LedgerEvent forged = new LedgerEvent(event.sequence(), event.paymentId(), event.tenantId(),
                event.type(), event.occurredAt(), Map.of("outcome", "DENY"),
                event.previousHash(), event.hash());

        assertThat(forged.isIntact()).isFalse();
    }
}
