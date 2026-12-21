package com.hiera.protocol.spi;

import com.hiera.common.model.Money;

import java.util.Map;

/** Protocol-agnostic view of a payment to be executed. */
public record PaymentContext(
        String paymentId,
        String tenantId,
        String merchant,
        Money amount,
        String credential,
        Map<String, String> metadata
) {

    public PaymentContext {
        metadata = Map.copyOf(metadata);
    }
}
