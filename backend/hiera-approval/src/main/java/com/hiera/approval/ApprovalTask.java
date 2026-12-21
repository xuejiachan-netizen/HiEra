package com.hiera.approval;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** A human approval task created when a payment exceeds the tenant's approval threshold. */
public record ApprovalTask(
        String id,
        String paymentId,
        String tenantId,
        String reason,
        List<String> approvers,
        Instant createdAt,
        Instant expiresAt,
        Status status,
        String decidedBy,
        String comment,
        Instant decidedAt
) {

    public enum Status { PENDING, APPROVED, REJECTED, EXPIRED }

    public ApprovalTask {
        approvers = List.copyOf(approvers);
    }

    public static ApprovalTask create(String id, String paymentId, String tenantId, String reason,
                                      List<String> approvers, Instant now, long timeoutSeconds) {
        return new ApprovalTask(id, paymentId, tenantId, reason, approvers, now,
                now.plusSeconds(timeoutSeconds), Status.PENDING, null, null, null);
    }

    public boolean isPending() {
        return status == Status.PENDING;
    }

    public boolean isExpiredAt(Instant now) {
        return isPending() && now.isAfter(expiresAt);
    }

    public ApprovalTask decide(Status decision, String by, String comment, Instant now) {
        if (!isPending()) {
            throw new IllegalStateException("Approval task already decided: " + status);
        }
        return new ApprovalTask(id, paymentId, tenantId, reason, approvers, createdAt, expiresAt,
                decision, by, comment, now);
    }

    public ApprovalTask expire(Instant now) {
        return new ApprovalTask(id, paymentId, tenantId, reason, approvers, createdAt, expiresAt,
                Status.EXPIRED, null, null, now);
    }

    public Optional<String> decidedByOptional() {
        return Optional.ofNullable(decidedBy);
    }
}
