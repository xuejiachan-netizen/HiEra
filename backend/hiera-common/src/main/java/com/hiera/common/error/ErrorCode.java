package com.hiera.common.error;

/** Stable machine-readable error codes exposed over the API. */
public enum ErrorCode {
    INVALID_REQUEST("Invalid request"),
    NOT_FOUND("Not found"),
    DUPLICATE_REQUEST("Duplicate request"),
    UNAUTHORIZED("Unauthorized"),
    FORBIDDEN("Forbidden"),
    OUT_OF_STOCK("Out of stock"),
    INSUFFICIENT_STOCK("Insufficient stock"),
    PRICE_EXPIRED("Price expired"),
    INVALID_STATE("Invalid state transition"),
    PAYMENT_FAILED("Payment failed"),
    REFUND_EXCEEDS_PAID("Refund exceeds paid amount"),
    REFUND_HANDOFF("Refund timed out and requires manual review"),
    REFUND_UNRESOLVED("Refund result unresolved; do not claim success"),
    RISK_REJECTED("Risk rule rejected"),
    INTERNAL_ERROR("Internal error");

    private final String defaultMessage;

    ErrorCode(String defaultMessage) {
        this.defaultMessage = defaultMessage;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
