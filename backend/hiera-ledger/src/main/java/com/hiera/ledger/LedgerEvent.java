package com.hiera.ledger;

import com.hiera.common.crypto.Hashes;

import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/**
 * An immutable, hash-chained ledger event. {@code previousHash} links to the prior event,
 * so tampering with any historical record breaks verification of the chain.
 */
public record LedgerEvent(
        long sequence,
        String paymentId,
        String tenantId,
        LedgerEventType type,
        Instant occurredAt,
        Map<String, String> attributes,
        String previousHash,
        String hash
) {

    public LedgerEvent {
        attributes = Map.copyOf(attributes);
    }

    public static LedgerEvent create(long sequence, String paymentId, String tenantId,
                                     LedgerEventType type, Instant occurredAt,
                                     Map<String, String> attributes, String previousHash) {
        Map<String, String> sorted = new TreeMap<>(attributes);
        String hash = computeHash(sequence, paymentId, tenantId, type, occurredAt, sorted, previousHash);
        return new LedgerEvent(sequence, paymentId, tenantId, type, occurredAt, sorted, previousHash, hash);
    }

    /** Recomputes the hash from this event's content and compares it with the stored one. */
    public boolean isIntact() {
        String expected = computeHash(sequence, paymentId, tenantId, type, occurredAt,
                new TreeMap<>(attributes), previousHash);
        return expected.equals(hash);
    }

    private static String computeHash(long sequence, String paymentId, String tenantId,
                                      LedgerEventType type, Instant occurredAt,
                                      Map<String, String> attributes, String previousHash) {
        String payload = "%d|%s|%s|%s|%s|%s|%s".formatted(
                sequence, paymentId, tenantId, type, occurredAt, attributes, previousHash);
        return Hashes.sha256Hex(payload);
    }
}
