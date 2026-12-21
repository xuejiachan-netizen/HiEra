package com.hiera.orchestrator;

import com.hiera.common.model.Money;
import com.hiera.common.model.PaymentStatus;

import java.time.Instant;

/** A payment request moving through the orchestration pipeline. */
public record PaymentRequest(
        String id,
        String tenantId,
        String agentId,
        String merchant,
        Money amount,
        String purpose,
        String idempotencyKey,
        String mandateId,
        String credential,
        PaymentStatus status,
        String approvalTaskId,
        String protocolReference,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {

    public PaymentRequest {
        // record invariants: money already validated by Money
    }

    public static PaymentRequest newRequest(String id, String tenantId, String agentId, String merchant,
                                            Money amount, String purpose, String idempotencyKey,
                                            String mandateId, String credential, Instant now) {
        return new PaymentRequest(id, tenantId, agentId, merchant, amount, purpose, idempotencyKey,
                mandateId, credential, PaymentStatus.PENDING, null, null, null, now, now);
    }

    public PaymentRequest withStatus(PaymentStatus newStatus, Instant now) {
        return new PaymentRequest(id, tenantId, agentId, merchant, amount, purpose, idempotencyKey,
                mandateId, credential, newStatus, approvalTaskId, protocolReference, failureReason,
                createdAt, now);
    }

    public PaymentRequest awaitingApproval(String taskId, Instant now) {
        return new PaymentRequest(id, tenantId, agentId, merchant, amount, purpose, idempotencyKey,
                mandateId, credential, PaymentStatus.AWAITING_APPROVAL, taskId, protocolReference,
                failureReason, createdAt, now);
    }

    public PaymentRequest succeeded(String reference, Instant now) {
        return new PaymentRequest(id, tenantId, agentId, merchant, amount, purpose, idempotencyKey,
                mandateId, credential, PaymentStatus.SUCCEEDED, approvalTaskId, reference, null,
                createdAt, now);
    }

    public PaymentRequest failed(String reason, Instant now) {
        return new PaymentRequest(id, tenantId, agentId, merchant, amount, purpose, idempotencyKey,
                mandateId, credential, PaymentStatus.FAILED, approvalTaskId, protocolReference, reason,
                createdAt, now);
    }
}
