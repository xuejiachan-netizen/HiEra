package com.hiera.protocol.ap2;

import com.hiera.mandate.Mandate;
import com.hiera.mandate.MandateSigner;
import com.hiera.mandate.MandateVerifier;
import com.hiera.protocol.spi.PaymentContext;
import com.hiera.protocol.spi.PaymentProtocol;
import com.hiera.protocol.spi.ProtocolResult;
import com.hiera.common.model.Money;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * AP2-style adapter: a signed mandate plus a payment credential authorises the agent to pay.
 * Credential format: {@code ap2/<mandateId>/<signature>}.
 */
public class AP2Protocol implements PaymentProtocol {

    private static final String PREFIX = "ap2/";

    private final MandateStore mandates;
    private final MandateSigner signer;
    private final Clock clock;

    public AP2Protocol(MandateStore mandates, MandateSigner signer, Clock clock) {
        this.mandates = mandates;
        this.signer = signer;
        this.clock = clock;
    }

    @Override
    public String id() {
        return "ap2";
    }

    @Override
    public boolean supports(PaymentContext context) {
        return context.credential() != null && context.credential().startsWith(PREFIX);
    }

    @Override
    public ProtocolResult execute(PaymentContext context) {
        String[] parts = context.credential().split("/", 3);
        if (parts.length != 3) {
            return ProtocolResult.failure("Malformed AP2 credential");
        }
        String mandateId = parts[1];
        String signature = parts[2];
        Optional<Mandate> mandate = mandates.find(mandateId);
        if (mandate.isEmpty()) {
            return ProtocolResult.failure("Unknown mandate " + mandateId);
        }
        Instant now = clock.instant();
        MandateVerifier.verify(mandate.get(), signature, signer,
                context.merchant(), context.amount(), now);
        return ProtocolResult.success("ap2-" + mandateId);
    }

    /** Minimal mandate lookup; backed by the database in production. */
    public interface MandateStore {
        Optional<Mandate> find(String mandateId);
    }

    public static Money maxAmount(Mandate mandate) {
        return mandate.maxAmount();
    }
}
