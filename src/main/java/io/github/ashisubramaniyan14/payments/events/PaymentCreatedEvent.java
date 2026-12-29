package io.github.ashisubramaniyan14.payments.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to {@code payments.created}, keyed by source account so one account's events stay in order. */
public record PaymentCreatedEvent(UUID eventId, UUID paymentId, String sourceAccount,
                                  BigDecimal amount, String currency, Instant createdAt) {
}
