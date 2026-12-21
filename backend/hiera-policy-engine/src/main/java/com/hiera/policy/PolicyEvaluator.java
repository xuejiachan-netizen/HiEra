package com.hiera.policy;

import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.model.Money;
import com.hiera.mandate.MerchantPattern;

/**
 * Evaluates a payment against a tenant {@link Policy} and already-spent amounts.
 * Pure function of its inputs, which makes it easy to unit test and replay.
 */
public class PolicyEvaluator {

    public Decision evaluate(Policy policy, String merchant, Money amount,
                             Money spentToday, Money spentThisMonth) {
        if (!merchantAllowed(policy, merchant)) {
            return Decision.deny("Merchant %s is not in the allowlist".formatted(merchant));
        }
        if (amount.isGreaterThan(policy.maxPerTransaction())) {
            return Decision.deny("Amount exceeds per-transaction limit");
        }
        if (spentToday.plus(amount).isGreaterThan(policy.dailyLimit())) {
            return Decision.deny("Daily limit would be exceeded");
        }
        if (spentThisMonth.plus(amount).isGreaterThan(policy.monthlyLimit())) {
            return Decision.deny("Monthly limit would be exceeded");
        }
        boolean needsApproval = policy.approvalThreshold()
                .map(threshold -> amount.isGreaterThanOrEqual(threshold))
                .orElse(false);
        if (needsApproval) {
            return Decision.requireApproval("Amount at or above approval threshold", amount);
        }
        return Decision.allow("Within limits");
    }

    public void requireAllowed(Decision decision) {
        if (decision.outcome() == DecisionOutcome.DENY) {
            throw new HieraException(ErrorCode.QUOTA_EXCEEDED, decision.reason());
        }
    }

    private boolean merchantAllowed(Policy policy, String merchant) {
        return policy.merchantAllowlist().stream()
                .anyMatch(pattern -> MerchantPattern.matches(pattern, merchant));
    }
}
