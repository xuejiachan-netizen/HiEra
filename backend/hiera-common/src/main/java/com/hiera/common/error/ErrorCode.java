package com.hiera.common.error;

/** Stable machine-readable error codes exposed over the API. */
public enum ErrorCode {
    INVALID_REQUEST("Invalid request"),
    QUOTA_EXCEEDED("Quota exceeded"),
    MERCHANT_NOT_ALLOWED("Merchant not allowed"),
    INVALID_MANDATE("Invalid mandate"),
    DUPLICATE_REQUEST("Duplicate request"),
    APPROVAL_TIMEOUT("Approval timed out"),
    PROTOCOL_UNSUPPORTED("Protocol unsupported"),
    PAYMENT_FAILED("Payment failed"),
    NOT_FOUND("Not found");

    private final String defaultMessage;

    ErrorCode(String defaultMessage) {
        this.defaultMessage = defaultMessage;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
