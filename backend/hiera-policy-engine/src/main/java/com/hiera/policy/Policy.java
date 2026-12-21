package com.hiera.policy;

import com.hiera.common.model.Money;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Tenant policy. Rules are evaluated in order; the first matching rule decides.
 */
public record Policy(
        String tenantId,
        int version,
        Money maxPerTransaction,
        Money dailyLimit,
        Money monthlyLimit,
        Set<String> merchantAllowlist,
        Money approvalRequiredAbove,
        List<String> approvers,
        long approvalTimeoutSeconds,
        boolean escalateOnTimeout
) {

    public Policy {
        merchantAllowlist = Set.copyOf(merchantAllowlist);
        approvers = List.copyOf(approvers);
    }

    /** Threshold above which a human must approve; empty means no human approval configured. */
    public Optional<Money> approvalThreshold() {
        return Optional.ofNullable(approvalRequiredAbove);
    }
}
