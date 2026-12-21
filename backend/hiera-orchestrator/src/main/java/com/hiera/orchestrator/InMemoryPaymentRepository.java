package com.hiera.orchestrator;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** In-memory payment store; production uses PostgreSQL with the same contract. */
public class InMemoryPaymentRepository implements PaymentRepository {

    private final ConcurrentMap<String, PaymentRequest> byId = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> byIdempotencyKey = new ConcurrentHashMap<>();

    @Override
    public PaymentRequest save(PaymentRequest request) {
        byId.put(request.id(), request);
        byIdempotencyKey.put(request.idempotencyKey(), request.id());
        return request;
    }

    @Override
    public Optional<PaymentRequest> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** Replay protection: returns the original payment for a repeated idempotency key (FR-26). */
    @Override
    public Optional<PaymentRequest> findByIdempotencyKey(String key) {
        return Optional.ofNullable(byIdempotencyKey.get(key)).map(byId::get);
    }
}
