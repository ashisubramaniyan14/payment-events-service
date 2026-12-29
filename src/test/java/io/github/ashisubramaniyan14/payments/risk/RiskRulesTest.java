package io.github.ashisubramaniyan14.payments.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

class RiskRulesTest {

    private final RiskRules rules = new RiskRules(new BigDecimal("10000.00"), 5);

    @Test
    void approvesPaymentWithinLimits() {
        RiskDecision decision = rules.evaluate(new BigDecimal("250.00"), 1);

        assertThat(decision.status()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(decision.reason()).isNull();
    }

    @ParameterizedTest(name = "amount {0} -> {1}")
    @CsvSource({
            "9999.99, APPROVED",
            "10000.00, APPROVED",
            "10000.01, FLAGGED"
    })
    void appliesAmountLimitAtBoundary(BigDecimal amount, PaymentStatus expected) {
        assertThat(rules.evaluate(amount, 1).status()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} payments in window -> {1}")
    @CsvSource({"5, APPROVED", "6, FLAGGED"})
    void appliesVelocityLimitAtBoundary(long paymentsInWindow, PaymentStatus expected) {
        assertThat(rules.evaluate(new BigDecimal("10.00"), paymentsInWindow).status()).isEqualTo(expected);
    }

    @Test
    void explainsWhyPaymentWasFlagged() {
        assertThat(rules.evaluate(new BigDecimal("25000.00"), 1).reason())
                .isEqualTo("amount 25000.00 exceeds limit 10000.00");
        assertThat(rules.evaluate(new BigDecimal("10.00"), 7).reason())
                .isEqualTo("velocity: 7 payments in window exceeds limit 5");
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThatThrownBy(() -> new RiskRules(BigDecimal.TEN, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
