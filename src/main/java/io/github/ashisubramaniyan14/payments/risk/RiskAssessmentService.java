package io.github.ashisubramaniyan14.payments.risk;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.ashisubramaniyan14.payments.config.PaymentProperties;
import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentRepository;
import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;
import io.github.ashisubramaniyan14.payments.events.PaymentProcessedEvent;
import io.github.ashisubramaniyan14.payments.service.PaymentNotFoundException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Service
public class RiskAssessmentService {

    private final PaymentRepository repository;
    private final RiskRules rules;
    private final Duration velocityWindow;
    private final Clock clock;
    private final MeterRegistry meters;
    private final Timer assessmentTimer;

    public RiskAssessmentService(PaymentRepository repository, PaymentProperties props, Clock clock, MeterRegistry meters) {
        this.repository = repository;
        this.rules = new RiskRules(props.risk().maxAmount(), props.risk().velocityLimit());
        this.velocityWindow = props.risk().velocityWindow();
        this.clock = clock;
        this.meters = meters;
        this.assessmentTimer = Timer.builder("payments.risk.assessment")
                .description("Time to run the risk check for one payment")
                .publishPercentileHistogram()
                .register(meters);
    }

    /**
     * Decides a pending payment. Returns empty if it was already decided, which makes
     * the Kafka consumer idempotent when a message is delivered more than once.
     */
    @Transactional
    public Optional<PaymentProcessedEvent> assess(UUID paymentId) {
        return assessmentTimer.record(() -> {
            Payment payment = repository.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
            if (payment.getStatus() != PaymentStatus.PENDING) {
                return Optional.<PaymentProcessedEvent>empty();
            }
            long recent = repository.countBySourceAccountAndCreatedAtBetween(
                    payment.getSourceAccount(), payment.getCreatedAt().minus(velocityWindow), payment.getCreatedAt());
            RiskDecision decision = rules.evaluate(payment.getAmount(), recent);
            payment.decide(decision.status(), decision.reason(), clock.instant());
            meters.counter("payments.decisions", "status", decision.status().name()).increment();
            return Optional.of(new PaymentProcessedEvent(payment.getId(), decision.status(), decision.reason(), clock.instant()));
        });
    }
}
