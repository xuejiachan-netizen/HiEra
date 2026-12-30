package com.hiera.data.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Polling view for timed-out refund intents (Q01 reconciliation). */
@Mapper
public interface RefundReconcileMapper {

    @Select("""
            SELECT r.id, r.after_sale_id, r.payment_id, r.amount, r.currency, r.status,
                   r.external_ref, r.provider_scope, r.idempotency_key, r.attempt_count,
                   r.deadline_at, r.next_poll_at, r.last_error, r.created_at
            FROM refunds r
            WHERE r.status IN ('SUBMITTED', 'UNKNOWN', 'PROCESSING')
              AND (r.next_poll_at IS NULL OR r.next_poll_at <= #{now})
            ORDER BY r.created_at ASC LIMIT 100
            """)
    List<Map<String, Object>> dueRefunds(Instant now);
}
