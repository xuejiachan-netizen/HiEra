package com.hiera.protocol.spi;

import java.util.List;
import java.util.ServiceLoader;

/** Discovers protocol adapters via {@link ServiceLoader}; a new protocol is a new jar plus a service file. */
public final class ProtocolRegistry {

    private final List<PaymentProtocol> protocols;

    public ProtocolRegistry() {
        this(ServiceLoader.load(PaymentProtocol.class).stream()
                .map(ServiceLoader.Provider::get)
                .toList());
    }

    public ProtocolRegistry(List<PaymentProtocol> protocols) {
        this.protocols = List.copyOf(protocols);
    }

    public List<String> available() {
        return protocols.stream().map(PaymentProtocol::id).toList();
    }

    public PaymentProtocol resolve(PaymentContext context) {
        return protocols.stream()
                .filter(protocol -> protocol.supports(context))
                .findFirst()
                .orElseThrow(() -> new com.hiera.common.error.HieraException(
                        com.hiera.common.error.ErrorCode.PROTOCOL_UNSUPPORTED,
                        "No protocol adapter for payment " + context.paymentId()));
    }
}
