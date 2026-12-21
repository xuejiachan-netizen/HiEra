package com.hiera.protocol.spi;

/** A payment protocol adapter (x402, AP2, ACP, MPP ...) registered through Java's ServiceLoader. */
public interface PaymentProtocol {

    /** Stable identifier, e.g. {@code x402} or {@code ap2}. */
    String id();

    /** Whether this adapter can handle the given request shape. */
    boolean supports(PaymentContext context);

    /** Translates the request, performs the protocol exchange and returns the result. */
    ProtocolResult execute(PaymentContext context);
}
