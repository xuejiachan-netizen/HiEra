package com.hiera.api.config;

import com.hiera.api.persistence.JdbcApprovalService;
import com.hiera.api.persistence.JdbcLedger;
import com.hiera.api.persistence.JdbcPaymentRepository;
import com.hiera.approval.ApprovalService;
import com.hiera.approval.InMemoryApprovalService;
import com.hiera.ledger.InMemoryLedger;
import com.hiera.ledger.Ledger;
import com.hiera.mandate.MandateSigner;
import com.hiera.orchestrator.InMemoryPaymentRepository;
import com.hiera.orchestrator.PaymentOrchestrator;
import com.hiera.orchestrator.PaymentRepository;
import com.hiera.policy.PolicyEvaluator;
import com.hiera.protocol.ap2.AP2Protocol;
import com.hiera.protocol.spi.PaymentProtocol;
import com.hiera.protocol.spi.ProtocolRegistry;
import com.hiera.protocol.x402.X402Protocol;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Configuration
@EnableTransactionManagement
public class HieraConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public Ledger ledger(ObjectProvider<JdbcTemplate> jdbcProvider, Clock clock) {
        JdbcTemplate jdbc = jdbcProvider.getIfAvailable();
        return jdbc != null ? new JdbcLedger(jdbc, clock) : new InMemoryLedger(clock);
    }

    @Bean
    public ApprovalService approvalService(ObjectProvider<JdbcTemplate> jdbcProvider, Clock clock) {
        JdbcTemplate jdbc = jdbcProvider.getIfAvailable();
        return jdbc != null ? new JdbcApprovalService(jdbc, clock) : new InMemoryApprovalService(clock);
    }

    @Bean
    public PaymentRepository paymentRepository(ObjectProvider<JdbcTemplate> jdbcProvider) {
        JdbcTemplate jdbc = jdbcProvider.getIfAvailable();
        return jdbc != null ? new JdbcPaymentRepository(jdbc) : new InMemoryPaymentRepository();
    }

    @Bean
    public PolicyEvaluator policyEvaluator() {
        return new PolicyEvaluator();
    }

    @Bean
    public MandateSigner mandateSigner() {
        return MandateSigner.generate();
    }

    @Bean
    public ProtocolRegistry protocolRegistry(Clock clock, MandateSigner mandateSigner) {
        AP2Protocol.MandateStore store = mandateId -> Optional.empty();
        List<PaymentProtocol> protocols = List.of(
                new X402Protocol(),
                new AP2Protocol(store, mandateSigner, clock));
        return new ProtocolRegistry(protocols);
    }

    @Bean
    public PaymentOrchestrator paymentOrchestrator(PaymentRepository repository,
                                                   PolicyEvaluator evaluator,
                                                   ProtocolRegistry protocols,
                                                   ApprovalService approvals,
                                                   Ledger ledger,
                                                   Clock clock) {
        return new PaymentOrchestrator(repository, evaluator, protocols, approvals, ledger, clock);
    }
}
