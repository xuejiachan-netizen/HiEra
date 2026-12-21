package com.hiera.policy;

import com.hiera.common.model.Money;

import java.util.List;

/** Result of evaluating a payment request against policy and spend history. */
public record Decision(
        DecisionOutcome outcome,
        String reason,
        List<String> matchedRules
) {

    public Decision {
        matchedRules = List.copyOf(matchedRules);
    }

    public static Decision allow(String reason) {
        return new Decision(DecisionOutcome.ALLOW, reason, List.of());
    }

    public static Decision requireApproval(String reason, Money amount) {
        return new Decision(DecisionOutcome.REQUIRE_APPROVAL,
                "%s (%s %s)".formatted(reason, amount.amount(), amount.currency()), List.of());
    }

    public static Decision deny(String reason) {
        return new Decision(DecisionOutcome.DENY, reason, List.of());
    }
}
