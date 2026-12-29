package io.github.ashisubramaniyan14.payments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final Instant T0 = Instant.parse("2027-01-15T10:00:00Z");

    @Test
    void recordsDecisionOnce() {
        Payment p = Payment.pending("A", "B", BigDecimal.TEN, "USD", null, T0);

        p.decide(PaymentStatus.FLAGGED, "too large", T0.plusSeconds(1));

        assertThat(p.getStatus()).isEqualTo(PaymentStatus.FLAGGED);
        assertThat(p.getRiskReason()).isEqualTo("too large");
        assertThat(p.getUpdatedAt()).isEqualTo(T0.plusSeconds(1));
        assertThatThrownBy(() -> p.decide(PaymentStatus.APPROVED, null, T0.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsPendingAsDecision() {
        Payment p = Payment.pending("A", "B", BigDecimal.TEN, "USD", null, T0);

        assertThatThrownBy(() -> p.decide(PaymentStatus.PENDING, null, T0)).isInstanceOf(IllegalArgumentException.class);
    }
}
