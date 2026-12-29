package io.github.ashisubramaniyan14.payments.risk;

import java.math.BigDecimal;
import java.util.Objects;

/** Pure rule logic with no Spring or database dependencies, so it is easy to unit test. */
public final class RiskRules {

    private final BigDecimal maxAmount;
    private final int velocityLimit;

    public RiskRules(BigDecimal maxAmount, int velocityLimit) {
        this.maxAmount = Objects.requireNonNull(maxAmount);
        if (velocityLimit < 1) {
            throw new IllegalArgumentException("velocityLimit must be at least 1");
        }
        this.velocityLimit = velocityLimit;
    }

    /**
     * @param amount                    the payment amount
     * @param paymentsInWindowInclusive payments from the same account in the velocity window, including this one
     */
    public RiskDecision evaluate(BigDecimal amount, long paymentsInWindowInclusive) {
        if (amount.compareTo(maxAmount) > 0) {
            return RiskDecision.flag("amount " + amount.toPlainString() + " exceeds limit " + maxAmount.toPlainString());
        }
        if (paymentsInWindowInclusive > velocityLimit) {
            return RiskDecision.flag("velocity: " + paymentsInWindowInclusive + " payments in window exceeds limit " + velocityLimit);
        }
        return RiskDecision.approve();
    }
}
