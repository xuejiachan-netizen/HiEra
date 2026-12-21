package com.hiera.common.model;

/** Lifecycle of a payment request. */
public enum PaymentStatus {
    PENDING,
    DECIDED,
    AWAITING_APPROVAL,
    EXECUTING,
    SUCCEEDED,
    FAILED,
    REJECTED,
    EXPIRED
}
