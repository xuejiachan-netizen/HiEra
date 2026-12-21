package com.hiera.api.persistence;

import com.hiera.approval.ApprovalService;
import com.hiera.approval.ApprovalTask;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class JdbcApprovalService implements ApprovalService {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public JdbcApprovalService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private final RowMapper<ApprovalTask> mapper = (rs, rowNum) -> new ApprovalTask(
            rs.getString("id"),
            rs.getString("payment_id"),
            rs.getString("tenant_id"),
            rs.getString("reason"),
            splitApprovers(rs.getString("approvers")),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("expires_at").toInstant(),
            ApprovalTask.Status.valueOf(rs.getString("status")),
            rs.getString("decided_by"),
            rs.getString("comment"),
            rs.getTimestamp("decided_at") == null ? null : rs.getTimestamp("decided_at").toInstant()
    );

    private static List<String> splitApprovers(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        return Arrays.asList(joined.split(","));
    }

    private int save(ApprovalTask t) {
        return jdbc.update("""
                INSERT INTO approval_tasks (id, payment_id, tenant_id, reason, approvers,
                    created_at, expires_at, status, decided_by, comment, decided_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    payment_id=EXCLUDED.payment_id, tenant_id=EXCLUDED.tenant_id, reason=EXCLUDED.reason,
                    approvers=EXCLUDED.approvers, created_at=EXCLUDED.created_at, expires_at=EXCLUDED.expires_at,
                    status=EXCLUDED.status, decided_by=EXCLUDED.decided_by, comment=EXCLUDED.comment,
                    decided_at=EXCLUDED.decided_at
                """,
                t.id(), t.paymentId(), t.tenantId(), t.reason(), String.join(",", t.approvers()),
                Timestamp.from(t.createdAt()), Timestamp.from(t.expiresAt()), t.status().name(),
                t.decidedBy(), t.comment(),
                t.decidedAt() == null ? null : Timestamp.from(t.decidedAt()));
    }

    @Override
    public ApprovalTask request(ApprovalTask task) {
        save(task);
        return task;
    }

    @Override
    public Optional<ApprovalTask> get(String id) {
        return jdbc.query("SELECT * FROM approval_tasks WHERE id = ?", mapper, id).stream().findFirst();
    }

    @Override
    public ApprovalTask approve(String id, String by, String comment) {
        return decide(id, ApprovalTask.Status.APPROVED, by, comment);
    }

    @Override
    public ApprovalTask reject(String id, String by, String comment) {
        return decide(id, ApprovalTask.Status.REJECTED, by, comment);
    }

    @Override
    public List<ApprovalTask> pending() {
        return jdbc.query("SELECT * FROM approval_tasks WHERE status = 'PENDING' ORDER BY created_at", mapper);
    }

    @Override
    public List<ApprovalTask> expireOverdue() {
        Instant now = clock.instant();
        List<ApprovalTask> overdue = jdbc.query(
                "SELECT * FROM approval_tasks WHERE status = 'PENDING' AND expires_at < ?", mapper, Timestamp.from(now));
        for (ApprovalTask t : overdue) {
            save(t.expire(now));
        }
        return overdue.stream().map(t -> t.expire(now)).toList();
    }

    private ApprovalTask decide(String id, ApprovalTask.Status decision, String by, String comment) {
        ApprovalTask current = get(id).orElseThrow(() -> new IllegalArgumentException("Unknown approval task: " + id));
        ApprovalTask decided = current.decide(decision, by, comment, clock.instant());
        save(decided);
        return decided;
    }
}
