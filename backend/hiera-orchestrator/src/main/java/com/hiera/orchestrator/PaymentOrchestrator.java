package com.hiera.orchestrator;

import com.hiera.approval.ApprovalService;
import com.hiera.approval.ApprovalTask;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.model.Money;
import com.hiera.common.model.PaymentStatus;
import com.hiera.ledger.Ledger;
import com.hiera.ledger.LedgerEventType;
import com.hiera.policy.Decision;
import com.hiera.policy.DecisionOutcome;
import com.hiera.policy.Policy;
import com.hiera.policy.PolicyEvaluator;
import com.hiera.protocol.spi.PaymentContext;
import com.hiera.protocol.spi.ProtocolRegistry;
import com.hiera.protocol.spi.ProtocolResult;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates the payment lifecycle: policy evaluation, human approval, protocol execution
 * and ledger recording. Every state change is appended to the ledger.
 */
public class PaymentOrchestrator {

    private final PaymentRepository repository;
    private final PolicyEvaluator policyEvaluator;
    private final ProtocolRegistry protocols;
    private final ApprovalService approvals;
    private final Ledger ledger;
    private final Clock clock;

    public PaymentOrchestrator(PaymentRepository repository, PolicyEvaluator policyEvaluator,
                               ProtocolRegistry protocols, ApprovalService approvals,
                               Ledger ledger, Clock clock) {
        this.repository = repository;
        this.policyEvaluator = policyEvaluator;
        this.protocols = protocols;
        this.approvals = approvals;
        this.ledger = ledger;
        this.clock = clock;
    }

    /** Creates and evaluates a payment. Returns it either succeeded, awaiting approval, or rejected. */
    public PaymentRequest submit(PaymentRequest input, Policy policy, Money spentToday, Money spentThisMonth) {
        repository.findByIdempotencyKey(input.idempotencyKey()).ifPresent(existing -> {
            throw new HieraException(ErrorCode.DUPLICATE_REQUEST,
                    "Duplicate idempotency key, existing payment " + existing.id());
        });
        PaymentRequest request = repository.save(input);
        ledger.append(request.id(), request.tenantId(), LedgerEventType.MANDATE_VERIFIED,
                Map.of("mandateId", String.valueOf(request.mandateId())));

        Decision decision = policyEvaluator.evaluate(policy, request.merchant(), request.amount(),
                spentToday, spentThisMonth);
        ledger.append(request.id(), request.tenantId(), LedgerEventType.POLICY_EVALUATED,
                Map.of("outcome", decision.outcome().name(), "reason", decision.reason()));

        return switch (decision.outcome()) {
            case DENY -> reject(request, decision.reason());
            case REQUIRE_APPROVAL -> awaitApproval(request, policy, decision);
            case ALLOW -> execute(request);
        };
    }

    /** Called after a human approves; runs the payment. */
    public PaymentRequest approveAndExecute(String paymentId, String approver, String comment) {
        PaymentRequest request = require(paymentId);
        ApprovalTask task = approvals.get(request.approvalTaskId())
                .orElseThrow(() -> new HieraException(ErrorCode.NOT_FOUND, "Approval task missing"));
        approvals.approve(task.id(), approver, comment);
        ledger.append(paymentId, request.tenantId(), LedgerEventType.APPROVED,
                Map.of("by", approver, "comment", String.valueOf(comment)));
        return execute(repository.save(request.withStatus(PaymentStatus.EXECUTING, clock.instant())));
    }

    public PaymentRequest rejectByApprover(String paymentId, String approver, String comment) {
        PaymentRequest request = require(paymentId);
        approvals.reject(request.approvalTaskId(), approver, comment);
        ledger.append(paymentId, request.tenantId(), LedgerEventType.REJECTED,
                Map.of("by", approver, "comment", String.valueOf(comment)));
        return repository.save(request.withStatus(PaymentStatus.REJECTED, clock.instant()));
    }

    private PaymentRequest awaitApproval(PaymentRequest request, Policy policy, Decision decision) {
        ApprovalTask task = ApprovalTask.create(UUID.randomUUID().toString(), request.id(),
                request.tenantId(), decision.reason(), policy.approvers(), clock.instant(),
                policy.approvalTimeoutSeconds());
        approvals.request(task);
        ledger.append(request.id(), request.tenantId(), LedgerEventType.APPROVAL_REQUESTED,
                Map.of("taskId", task.id(), "approvers", String.join(",", task.approvers())));
        return repository.save(request.awaitingApproval(task.id(), clock.instant()));
    }

    private PaymentRequest reject(PaymentRequest request, String reason) {
        ledger.append(request.id(), request.tenantId(), LedgerEventType.REJECTED, Map.of("reason", reason));
        return repository.save(request.withStatus(PaymentStatus.REJECTED, clock.instant()));
    }

    private PaymentRequest execute(PaymentRequest request) {
        PaymentContext context = new PaymentContext(request.id(), request.tenantId(),
                request.merchant(), request.amount(), request.credential(), Map.of());
        ProtocolResult result = protocols.resolve(context).execute(context);
        if (result.success()) {
            ledger.append(request.id(), request.tenantId(), LedgerEventType.PAYMENT_SETTLED,
                    Map.of("reference", String.valueOf(result.reference())));
            return repository.save(request.succeeded(result.reference(), clock.instant()));
        }
        ledger.append(request.id(), request.tenantId(), LedgerEventType.PAYMENT_FAILED,
                Map.of("message", String.valueOf(result.message())));
        return repository.save(request.failed(result.message(), clock.instant()));
    }

    private PaymentRequest require(String paymentId) {
        return repository.find(paymentId)
                .orElseThrow(() -> new HieraException(ErrorCode.NOT_FOUND, "Payment not found: " + paymentId));
    }
}
