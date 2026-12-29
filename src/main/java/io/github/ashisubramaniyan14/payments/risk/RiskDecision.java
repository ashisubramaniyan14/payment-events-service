package io.github.ashisubramaniyan14.payments.risk;

import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

public record RiskDecision(PaymentStatus status, String reason) {

    public static RiskDecision approve() {
        return new RiskDecision(PaymentStatus.APPROVED, null);
    }

    public static RiskDecision flag(String reason) {
        return new RiskDecision(PaymentStatus.FLAGGED, reason);
    }
}
