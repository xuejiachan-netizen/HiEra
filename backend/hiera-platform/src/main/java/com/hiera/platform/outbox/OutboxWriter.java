package com.hiera.platform.outbox;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.event.DomainEvent;
import com.hiera.data.entity.OutboxEvent;
import com.hiera.data.mapper.OutboxEventMapper;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Persists domain events inside the caller's local DB transaction. */
@Component
public class OutboxWriter {

    private final OutboxEventMapper mapper;

    public OutboxWriter(OutboxEventMapper mapper) {
        this.mapper = mapper;
    }

    public void append(DomainEvent event) {
        OutboxEvent row = new OutboxEvent();
        row.setEventId(event.eventId());
        row.setAggregateType(event.aggregateType());
        row.setAggregateId(event.aggregateId());
        row.setEventType(event.eventType());
        row.setTopic(event.topic());
        row.setPayload(toJson(event.payload()));
        row.setStatus("PENDING");
        row.setRetryCount(0);
        row.setOccurredAt(event.occurredAt());
        mapper.insert(row);
    }

    public java.util.List<OutboxEvent> pending(int limit) {
        return mapper.selectList(new LambdaQueryWrapper<OutboxEvent>()
                .eq(OutboxEvent::getStatus, "PENDING")
                .orderByAsc(OutboxEvent::getOccurredAt)
                .last("LIMIT " + limit));
    }

    public void markPublished(String eventId, Instant at) {
        mapper.update(null, new LambdaUpdateWrapper<OutboxEvent>()
                .set(OutboxEvent::getStatus, "PUBLISHED")
                .set(OutboxEvent::getPublishedAt, at)
                .eq(OutboxEvent::getEventId, eventId));
    }

    public void markFailed(String eventId, String error) {
        mapper.update(null, new LambdaUpdateWrapper<OutboxEvent>()
                .setSql("retry_count = retry_count + 1")
                .set(OutboxEvent::getLastError, error)
                .eq(OutboxEvent::getEventId, eventId));
    }

    public record PendingEvent(String eventId, String topic, String eventType, String aggregateId, String payload) {
    }

    private static String toJson(java.util.Map<String, String> payload) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (var e : new java.util.TreeMap<>(payload).entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":\"").append(escape(e.getValue())).append('"');
        }
        return sb.append('}').toString();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
