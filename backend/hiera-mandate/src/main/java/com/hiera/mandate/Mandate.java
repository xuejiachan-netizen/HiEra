package com.hiera.mandate;

import com.hiera.common.model.Money;

import java.time.Instant;
import java.util.Set;

/**
 * A signed authorisation recording what a principal allowed an agent to do.
 * Amount bounds, merchant allow-list and validity window constrain autonomous execution.
 */
public record Mandate(
        String id,
        String tenantId,
        String agentId,
        String principal,
        Money maxAmount,
        Set<String> merchantAllowlist,
        Instant issuedAt,
        Instant expiresAt,
        String nonce
) {

    public Mandate {
        merchantAllowlist = Set.copyOf(merchantAllowlist);
    }

    /** Canonical payload that is signed and verified. */
    public String canonicalPayload() {
        return String.join("|",
                id, tenantId, agentId, principal,
                maxAmount.amount().toPlainString(), maxAmount.currency(),
                String.join(",", merchantAllowlist.stream().sorted().toList()),
                issuedAt.toString(), expiresAt.toString(), nonce);
    }

    public boolean isValidAt(Instant now) {
        return !now.isBefore(issuedAt) && now.isBefore(expiresAt);
    }

    public boolean allows(String merchant, Money amount) {
        boolean merchantOk = merchantAllowlist.stream()
                .anyMatch(pattern -> MerchantPattern.matches(pattern, merchant));
        return merchantOk && !amount.isGreaterThan(maxAmount);
    }
}
