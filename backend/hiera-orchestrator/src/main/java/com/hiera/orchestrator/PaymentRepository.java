package com.hiera.orchestrator;

import java.util.Optional;

/** Payment persistence contract. Implementations must enforce idempotency-key uniqueness. */
public interface PaymentRepository {

    /** Inserts a new payment or updates the existing one with the same id. */
    PaymentRequest save(PaymentRequest request);

    Optional<PaymentRequest> find(String id);

    /** Replay protection: returns the original payment for a repeated idempotency key (FR-26). */
    Optional<PaymentRequest> findByIdempotencyKey(String key);
}
