package com.hiera.platform.outbox;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

/**
 * Scans pending outbox rows and dispatches them to a sink (RocketMQ in P2, no-op logger in P1).
 * Guarded by a PostgreSQL advisory lock so only one instance relays at a time.
 */
@Component
public class OutboxRelay {

    private static final long RELAY_LOCK_KEY = 731_952_026_2027L;
    private final JdbcTemplate jdbc;
    private final OutboxWriter outbox;
    private final Consumer<OutboxWriter.PendingEvent> dispatcher;

    public OutboxRelay(JdbcTemplate jdbc, OutboxWriter outbox,
                       java.util.List<Consumer<OutboxWriter.PendingEvent>> dispatchers) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.dispatcher = dispatchers.isEmpty() ? event -> {} : dispatchers.getFirst();
    }

    @Scheduled(fixedDelayString = "${hiera.outbox.relay-interval-ms:2000}")
    public void relay() {
        Boolean locked = jdbc.queryForObject("SELECT pg_try_advisory_lock(" + RELAY_LOCK_KEY + ")", Boolean.class);
        if (!Boolean.TRUE.equals(locked)) return;
        try {
            for (var row : outbox.pending(100)) {
                OutboxWriter.PendingEvent event = new OutboxWriter.PendingEvent(
                        row.getEventId(), row.getTopic(), row.getEventType(),
                        row.getAggregateId(), row.getPayload());
                try {
                    dispatcher.accept(event);
                    outbox.markPublished(event.eventId(), java.time.Instant.now());
                } catch (Exception ex) {
                    outbox.markFailed(event.eventId(), String.valueOf(ex.getMessage()));
                }
            }
        } finally {
            jdbc.execute("SELECT pg_advisory_unlock(" + RELAY_LOCK_KEY + ")");
        }
    }
}
