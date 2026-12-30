package com.hiera.payment;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically resolves UNKNOWN refunds using the same provider idempotency key. */
@Component
public class RefundReconciler {

    private final PaymentService payments;

    public RefundReconciler(PaymentService payments) {
        this.payments = payments;
    }

    @Scheduled(fixedDelayString = "${hiera.refund.reconcile-interval-ms:5000}")
    public void reconcile() {
        payments.reconcileRefunds();
    }
}
