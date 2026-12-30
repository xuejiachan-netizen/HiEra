package com.hiera.ledger;

/** Event types recorded in the immutable ledger. */
public enum LedgerEventType {
    MANDATE_VERIFIED,
    POLICY_EVALUATED,
    APPROVAL_REQUESTED,
    APPROVED,
    REJECTED,
    PAYMENT_SUBMITTED,
    PAYMENT_SETTLED,
    PAYMENT_FAILED,
    RECONCILED,
    REFUND_REQUESTED,
    REFUND_SUCCEEDED,
    REFUND_UNKNOWN,
    REFUND_HANDOFF,
    POLICY_CHANGED,
    KEY_ROTATED
}
