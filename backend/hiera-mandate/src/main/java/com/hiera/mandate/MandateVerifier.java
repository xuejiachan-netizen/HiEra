package com.hiera.mandate;

import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.model.Money;

import java.time.Instant;

/** Validates a mandate against time, merchant and amount constraints before a payment runs. */
public final class MandateVerifier {

    private MandateVerifier() {
    }

    public static void verify(Mandate mandate, String signature, MandateSigner signer,
                              String merchant, Money amount, Instant now) {
        if (!signer.verify(mandate, signature)) {
            throw new HieraException(ErrorCode.INVALID_MANDATE, "Mandate signature verification failed");
        }
        if (!mandate.isValidAt(now)) {
            throw new HieraException(ErrorCode.INVALID_MANDATE, "Mandate expired or not yet valid");
        }
        if (!mandate.allows(merchant, amount)) {
            throw new HieraException(ErrorCode.MERCHANT_NOT_ALLOWED,
                    "Mandate does not allow merchant %s or amount %s %s"
                            .formatted(merchant, amount.amount(), amount.currency()));
        }
    }
}
