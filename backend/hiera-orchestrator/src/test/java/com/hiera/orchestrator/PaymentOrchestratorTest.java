package com.hiera.orchestrator;

import com.hiera.approval.ApprovalService;
import com.hiera.approval.InMemoryApprovalService;
import com.hiera.common.model.Money;
import com.hiera.common.model.PaymentStatus;
import com.hiera.ledger.InMemoryLedger;
import com.hiera.policy.Policy;
import com.hiera.policy.PolicyEvaluator;
import com.hiera.protocol.spi.PaymentProtocol;
import com.hiera.protocol.spi.ProtocolRegistry;
import com.hiera.protocol.x402.X402Protocol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentOrchestratorTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);
    private final InMemoryLedger ledger = new InMemoryLedger(clock);
    private final ApprovalService approvals = new InMemoryApprovalService(clock);
    private final PaymentRepository repository = new InMemoryPaymentRepository();
    private PaymentOrchestrator orchestrator;
    private Policy policy;

    @BeforeEach
    void setUp() {
        List<PaymentProtocol> protocols = List.of(new X402Protocol());
        orchestrator = new PaymentOrchestrator(repository, new PolicyEvaluator(),
                new ProtocolRegistry(protocols), approvals, ledger, clock);
        policy = new Policy("demo", 1,
                Money.of("100.00", "USD"), Money.of("1000.00", "USD"), Money.of("10000.00", "USD"),
                Set.of("api.openai.com", "stripe.com"), Money.of("50.00", "USD"),
                List.of("team-finance"), 7200, true);
    }

    @Test
    void withinLimitsSettlesAndRecordsLedger() {
        PaymentRequest result = orchestrator.submit(request("10.00", "api.openai.com", "idem-a"),
                policy, Money.zero("USD"), Money.zero("USD"));

        assertThat(result.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(result.protocolReference()).startsWith("x402-");
        assertThat(ledger.eventsFor(result.id())).extracting(event -> event.type().name())
                .containsExactly("MANDATE_VERIFIED", "POLICY_EVALUATED", "PAYMENT_SETTLED");
        assertThat(ledger.verifyChain()).isTrue();
    }

    @Test
    void aboveThresholdAwaitsApprovalThenExecutes() {
        PaymentRequest awaiting = orchestrator.submit(request("75.00", "stripe.com", "idem-b"),
                policy, Money.zero("USD"), Money.zero("USD"));
        assertThat(awaiting.status()).isEqualTo(PaymentStatus.AWAITING_APPROVAL);

        PaymentRequest settled = orchestrator.approveAndExecute(awaiting.id(), "alice", "ok");
        assertThat(settled.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(ledger.eventsFor(awaiting.id())).extracting(event -> event.type().name())
                .containsSubsequence("APPROVAL_REQUESTED", "APPROVED", "PAYMENT_SETTLED");
    }

    @Test
    void disallowedMerchantIsRejected() {
        PaymentRequest result = orchestrator.submit(request("5.00", "evil.example", "idem-c"),
                policy, Money.zero("USD"), Money.zero("USD"));
        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
    }

    @Test
    void dailyLimitIsEnforced() {
        PaymentRequest result = orchestrator.submit(request("10.00", "api.openai.com", "idem-d"),
                policy, Money.of("995.00", "USD"), Money.zero("USD"));
        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
    }

    @Test
    void duplicateIdempotencyKeyIsRejected() {
        orchestrator.submit(request("10.00", "api.openai.com", "idem-e"),
                policy, Money.zero("USD"), Money.zero("USD"));
        assertThatThrownBy(() -> orchestrator.submit(request("10.00", "api.openai.com", "idem-e"),
                policy, Money.zero("USD"), Money.zero("USD")))
                .hasMessageContaining("Duplicate idempotency key");
    }

    private PaymentRequest request(String amount, String merchant, String idempotencyKey) {
        return PaymentRequest.newRequest(UUID.randomUUID().toString(), "demo", "agent-1", merchant,
                Money.of(amount, "USD"), "test", idempotencyKey, "mandate-1",
                "x402/demo-payload", clock.instant());
    }
}
