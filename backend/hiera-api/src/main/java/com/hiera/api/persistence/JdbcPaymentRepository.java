package com.hiera.api.persistence;

import com.hiera.common.model.Money;
import com.hiera.common.model.PaymentStatus;
import com.hiera.orchestrator.PaymentRepository;
import com.hiera.orchestrator.PaymentRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

public class JdbcPaymentRepository implements PaymentRepository {

    private final JdbcTemplate jdbc;

    public JdbcPaymentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private final RowMapper<PaymentRequest> mapper = (rs, rowNum) -> new PaymentRequest(
            rs.getString("id"),
            rs.getString("tenant_id"),
            rs.getString("agent_id"),
            rs.getString("merchant"),
            new Money(rs.getBigDecimal("amount"), rs.getString("currency")),
            rs.getString("purpose"),
            rs.getString("idempotency_key"),
            rs.getString("mandate_id"),
            rs.getString("credential"),
            PaymentStatus.valueOf(rs.getString("status")),
            rs.getString("approval_task_id"),
            rs.getString("protocol_reference"),
            rs.getString("failure_reason"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant()
    );

    @Override
    public PaymentRequest save(PaymentRequest request) {
        jdbc.update("""
                INSERT INTO payments (id, tenant_id, agent_id, merchant, amount, currency, purpose,
                    idempotency_key, mandate_id, credential, status, approval_task_id,
                    protocol_reference, failure_reason, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    tenant_id=EXCLUDED.tenant_id, agent_id=EXCLUDED.agent_id, merchant=EXCLUDED.merchant,
                    amount=EXCLUDED.amount, currency=EXCLUDED.currency, purpose=EXCLUDED.purpose,
                    idempotency_key=EXCLUDED.idempotency_key, mandate_id=EXCLUDED.mandate_id,
                    credential=EXCLUDED.credential, status=EXCLUDED.status,
                    approval_task_id=EXCLUDED.approval_task_id, protocol_reference=EXCLUDED.protocol_reference,
                    failure_reason=EXCLUDED.failure_reason, created_at=EXCLUDED.created_at,
                    updated_at=EXCLUDED.updated_at
                """,
                request.id(), request.tenantId(), request.agentId(), request.merchant(),
                request.amount().amount(), request.amount().currency(), request.purpose(),
                request.idempotencyKey(), request.mandateId(), request.credential(),
                request.status().name(), request.approvalTaskId(), request.protocolReference(),
                request.failureReason(),
                Timestamp.from(request.createdAt()), Timestamp.from(request.updatedAt()));
        return request;
    }

    @Override
    public Optional<PaymentRequest> find(String id) {
        return jdbc.query("SELECT * FROM payments WHERE id = ?", mapper, id).stream().findFirst();
    }

    @Override
    public Optional<PaymentRequest> findByIdempotencyKey(String key) {
        return jdbc.query("SELECT * FROM payments WHERE idempotency_key = ?", mapper, key).stream().findFirst();
    }
}
