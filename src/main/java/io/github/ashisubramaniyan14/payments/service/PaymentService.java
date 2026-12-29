package io.github.ashisubramaniyan14.payments.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.ashisubramaniyan14.payments.api.CreatePaymentRequest;
import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentRepository;
import io.github.ashisubramaniyan14.payments.events.PaymentCreatedEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class PaymentService {

    private final PaymentRepository repository;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Counter createdCounter;

    public PaymentService(PaymentRepository repository, ApplicationEventPublisher events, Clock clock, MeterRegistry meters) {
        this.repository = repository;
        this.events = events;
        this.clock = clock;
        this.createdCounter = Counter.builder("payments.created").description("Payments accepted by the API").register(meters);
    }

    /**
     * Creates a PENDING payment and queues a PaymentCreatedEvent, which is sent to Kafka after commit.
     * A repeated Idempotency-Key returns the original payment instead of creating a duplicate.
     */
    @Transactional
    public CreateResult create(CreatePaymentRequest request, String idempotencyKey) {
        if (idempotencyKey != null) {
            if (idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
                throw new InvalidPaymentException("Idempotency-Key must be 1 to 64 characters");
            }
            var existing = repository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return new CreateResult(existing.get(), false);
            }
        }
        if (request.sourceAccount().equals(request.destinationAccount())) {
            throw new InvalidPaymentException("Source and destination accounts must be different");
        }
        Instant now = clock.instant();
        Payment payment = repository.save(Payment.pending(request.sourceAccount(), request.destinationAccount(),
                request.amount(), request.currency(), idempotencyKey, now));
        events.publishEvent(new PaymentCreatedEvent(UUID.randomUUID(), payment.getId(), payment.getSourceAccount(),
                payment.getAmount(), payment.getCurrency(), now));
        createdCounter.increment();
        return new CreateResult(payment, true);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID id) {
        return repository.findById(id).orElseThrow(() -> new PaymentNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Payment> recentForAccount(String account) {
        return repository.findTop50BySourceAccountOrderByCreatedAtDesc(account);
    }

    public record CreateResult(Payment payment, boolean created) {
    }
}
