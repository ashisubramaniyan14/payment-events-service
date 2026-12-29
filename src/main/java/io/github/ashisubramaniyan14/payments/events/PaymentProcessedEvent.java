package io.github.ashisubramaniyan14.payments.events;

import java.time.Instant;
import java.util.UUID;

import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

/** Published to {@code payments.processed} after the risk check decides a payment. */
public record PaymentProcessedEvent(UUID paymentId, PaymentStatus status, String reason, Instant processedAt) {
}
