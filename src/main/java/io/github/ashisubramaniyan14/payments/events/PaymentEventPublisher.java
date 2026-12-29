package io.github.ashisubramaniyan14.payments.events;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import io.github.ashisubramaniyan14.payments.config.PaymentProperties;

/**
 * Sends PaymentCreatedEvent to Kafka only after the database transaction commits,
 * so consumers never see an event for a payment that was rolled back.
 * (A transactional outbox would also cover a crash between commit and send; see README.)
 */
@Component
public class PaymentEventPublisher {

    private final KafkaTemplate<String, Object> kafka;
    private final PaymentProperties props;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafka, PaymentProperties props) {
        this.kafka = kafka;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCreated(PaymentCreatedEvent event) {
        kafka.send(props.topics().created(), event.sourceAccount(), event);
    }

    public void publishProcessed(PaymentProcessedEvent event) {
        kafka.send(props.topics().processed(), event.paymentId().toString(), event);
    }
}
