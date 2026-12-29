package io.github.ashisubramaniyan14.payments.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

public record PaymentResponse(UUID id, String sourceAccount, String destinationAccount, BigDecimal amount,
                              String currency, PaymentStatus status, String riskReason,
                              Instant createdAt, Instant updatedAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getSourceAccount(), p.getDestinationAccount(), p.getAmount(),
                p.getCurrency(), p.getStatus(), p.getRiskReason(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
