package com.hiera.protocol.spi;

/** Outcome of a protocol exchange. */
public record ProtocolResult(boolean success, String reference, String message) {

    public static ProtocolResult success(String reference) {
        return new ProtocolResult(true, reference, "ok");
    }

    public static ProtocolResult failure(String message) {
        return new ProtocolResult(false, null, message);
    }
}
