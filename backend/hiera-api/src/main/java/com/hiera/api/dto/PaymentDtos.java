package com.hiera.api.dto;

import com.hiera.common.model.Money;
import com.hiera.orchestrator.PaymentRequest;

import java.math.BigDecimal;

/** Payment views and commands exposed over REST. */
public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record CreatePaymentRequest(
            String tenantId,
            String agentId,
            String merchant,
            String amount,
            String currency,
            String purpose,
            String idempotencyKey,
            String mandateId,
            String credential
    ) {
        public Money money() {
            return new Money(new BigDecimal(amount), currency);
        }
    }

    public record PaymentView(
            String id,
            String tenantId,
            String agentId,
            String merchant,
            String amount,
            String currency,
            String purpose,
            String status,
            String approvalTaskId,
            String protocolReference,
            String failureReason
    ) {
        public static PaymentView of(PaymentRequest request) {
            return new PaymentView(request.id(), request.tenantId(), request.agentId(),
                    request.merchant(), request.amount().amount().toPlainString(),
                    request.amount().currency(), request.purpose(), request.status().name(),
                    request.approvalTaskId(), request.protocolReference(), request.failureReason());
        }
    }

    public record ApprovalDecision(String approver, String comment) {
    }
}
