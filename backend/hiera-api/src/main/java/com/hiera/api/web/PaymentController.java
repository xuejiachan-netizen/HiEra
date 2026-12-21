package com.hiera.api.web;

import com.hiera.api.dto.PaymentDtos.ApprovalDecision;
import com.hiera.api.dto.PaymentDtos.CreatePaymentRequest;
import com.hiera.api.dto.PaymentDtos.PaymentView;
import com.hiera.common.model.Money;
import com.hiera.orchestrator.PaymentOrchestrator;
import com.hiera.orchestrator.PaymentRepository;
import com.hiera.orchestrator.PaymentRequest;
import com.hiera.policy.Policy;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.UUID;

/** Payment lifecycle endpoints: submit, inspect, approve, reject. */
@RestController
@RequestMapping("/v1/payments")
public class PaymentController {

    private final PaymentOrchestrator orchestrator;
    private final PaymentRepository repository;
    private final Policy policy;
    private final Clock clock;

    public PaymentController(PaymentOrchestrator orchestrator, PaymentRepository repository,
                             Policy policy, Clock clock) {
        this.orchestrator = orchestrator;
        this.repository = repository;
        this.policy = policy;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentView submit(@RequestBody CreatePaymentRequest body) {
        Money amount = body.money();
        String currency = amount.currency();
        PaymentRequest request = PaymentRequest.newRequest(
                UUID.randomUUID().toString(),
                body.tenantId(),
                body.agentId(),
                body.merchant(),
                amount,
                body.purpose(),
                body.idempotencyKey(),
                body.mandateId(),
                body.credential(),
                clock.instant());
        PaymentRequest result = orchestrator.submit(request, policy,
                Money.zero(currency), Money.zero(currency));
        return PaymentView.of(result);
    }

    @GetMapping("/{id}")
    public PaymentView get(@PathVariable String id) {
        return PaymentView.of(repository.find(id)
                .orElseThrow(() -> new com.hiera.common.error.HieraException(
                        com.hiera.common.error.ErrorCode.NOT_FOUND, "Payment not found: " + id)));
    }

    @PostMapping("/{id}/approve")
    public PaymentView approve(@PathVariable String id, @RequestBody ApprovalDecision decision) {
        return PaymentView.of(orchestrator.approveAndExecute(id, decision.approver(), decision.comment()));
    }

    @PostMapping("/{id}/reject")
    public PaymentView reject(@PathVariable String id, @RequestBody ApprovalDecision decision) {
        return PaymentView.of(orchestrator.rejectByApprover(id, decision.approver(), decision.comment()));
    }

    @GetMapping
    public PaymentView byIdempotencyKey(@RequestParam("idempotencyKey") String key) {
        return repository.findByIdempotencyKey(key)
                .map(PaymentView::of)
                .orElseThrow(() -> new com.hiera.common.error.HieraException(
                        com.hiera.common.error.ErrorCode.NOT_FOUND, "No payment for key " + key));
    }
}
