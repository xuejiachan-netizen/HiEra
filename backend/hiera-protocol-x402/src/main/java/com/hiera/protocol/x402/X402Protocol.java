package com.hiera.protocol.x402;

import com.hiera.protocol.spi.PaymentContext;
import com.hiera.protocol.spi.PaymentProtocol;
import com.hiera.protocol.spi.ProtocolResult;

/**
 * x402 adapter: the server answers {@code 402 Payment Required}, the agent submits a signed
 * payment payload and retries. This reference implementation simulates the facilitator
 * settlement so the flow can be exercised end-to-end without a live chain.
 */
public class X402Protocol implements PaymentProtocol {

    public static final String CHALLENGE_HEADER = "X-402-Challenge";
    public static final String PAYMENT_HEADER = "X-402-Payment";
    private static final String PREFIX = "x402/";

    @Override
    public String id() {
        return "x402";
    }

    @Override
    public boolean supports(PaymentContext context) {
        return context.credential() != null && context.credential().startsWith(PREFIX);
    }

    @Override
    public ProtocolResult execute(PaymentContext context) {
        // 1. build the 402 challenge for the requested amount
        String challenge = challenge(context);
        // 2. decode the agent's signed payment payload
        String payload = context.credential().substring(PREFIX.length());
        if (payload.isBlank()) {
            return ProtocolResult.failure("Empty x402 payment payload");
        }
        // 3. hand to facilitator (simulated): verify payload against challenge and settle
        String reference = "x402-" + Integer.toHexString((challenge + payload).hashCode());
        return ProtocolResult.success(reference);
    }

    /** The 402 challenge a server would return for this payment. */
    public String challenge(PaymentContext context) {
        return "402 %s %s".formatted(context.amount().amount().toPlainString(), context.amount().currency());
    }
}
