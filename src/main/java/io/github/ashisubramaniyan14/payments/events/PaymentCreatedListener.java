package io.github.ashisubramaniyan14.payments.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import io.github.ashisubramaniyan14.payments.risk.RiskAssessmentService;

/** Consumes payments.created, runs the risk check, and publishes the decision to payments.processed. */
@Component
public class PaymentCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentCreatedListener.class);

    private final RiskAssessmentService riskService;
    private final PaymentEventPublisher publisher;

    public PaymentCreatedListener(RiskAssessmentService riskService, PaymentEventPublisher publisher) {
        this.riskService = riskService;
        this.publisher = publisher;
    }

    @KafkaListener(topics = "${payments.topics.created}", groupId = "risk-engine")
    public void onPaymentCreated(PaymentCreatedEvent event) {
        riskService.assess(event.paymentId()).ifPresentOrElse(
                processed -> {
                    log.info("payment={} status={} reason={}", processed.paymentId(), processed.status(), processed.reason());
                    publisher.publishProcessed(processed);
                },
                () -> log.info("payment={} already decided; skipping duplicate delivery", event.paymentId()));
    }
}
