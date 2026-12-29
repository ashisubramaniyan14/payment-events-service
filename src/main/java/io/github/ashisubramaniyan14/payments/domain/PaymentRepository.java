package io.github.ashisubramaniyan14.payments.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    /** Payments from one account created inside [from, to]; backed by idx_payments_source_created. */
    long countBySourceAccountAndCreatedAtBetween(String sourceAccount, Instant from, Instant to);

    List<Payment> findTop50BySourceAccountOrderByCreatedAtDesc(String sourceAccount);
}
