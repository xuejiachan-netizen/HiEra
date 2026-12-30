package com.hiera.common.event;

import java.time.Instant;
import java.util.Map;

/** Domain event envelope persisted in outbox_events before dispatch. */
public record DomainEvent(
        String eventId,
        String aggregateType,
        String aggregateId,
        String eventType,
        String topic,
        Map<String, String> payload,
        Instant occurredAt) {

    public static DomainEvent of(String eventId, String aggregateType, String aggregateId,
                                 String eventType, String topic, Map<String, String> payload, Instant occurredAt) {
        return new DomainEvent(eventId, aggregateType, aggregateId, eventType, topic, Map.copyOf(payload), occurredAt);
    }
}
