package io.github.ashisubramaniyan14.payments.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import io.github.ashisubramaniyan14.payments.api.CreatePaymentRequest;
import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentRepository;
import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;
import io.github.ashisubramaniyan14.payments.events.PaymentCreatedEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-15T10:00:00Z");
    private static final CreatePaymentRequest REQUEST =
            new CreatePaymentRequest("ACC-1", "ACC-2", new BigDecimal("125.50"), "USD");

    @Mock
    private PaymentRepository repository;
    @Mock
    private ApplicationEventPublisher events;

    private SimpleMeterRegistry meters;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        service = new PaymentService(repository, events, Clock.fixed(NOW, ZoneOffset.UTC), meters);
    }

    @Test
    void createsPendingPaymentAndQueuesEvent() {
        when(repository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentService.CreateResult result = service.create(REQUEST, null);

        assertThat(result.created()).isTrue();
        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(result.payment().getCreatedAt()).isEqualTo(NOW);

        ArgumentCaptor<PaymentCreatedEvent> event = ArgumentCaptor.forClass(PaymentCreatedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().paymentId()).isEqualTo(result.payment().getId());
        assertThat(event.getValue().sourceAccount()).isEqualTo("ACC-1");
        assertThat(meters.get("payments.created").counter().count()).isEqualTo(1.0);
    }

    @Test
    void returnsOriginalPaymentForRepeatedIdempotencyKey() {
        Payment existing = Payment.pending("ACC-1", "ACC-2", new BigDecimal("125.50"), "USD", "key-1", NOW);
        when(repository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        PaymentService.CreateResult result = service.create(REQUEST, "key-1");

        assertThat(result.created()).isFalse();
        assertThat(result.payment()).isSameAs(existing);
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void rejectsPaymentToSameAccount() {
        CreatePaymentRequest sameAccount = new CreatePaymentRequest("ACC-1", "ACC-1", BigDecimal.TEN, "USD");

        assertThatThrownBy(() -> service.create(sameAccount, null))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessageContaining("must be different");
        verify(repository, never()).save(any());
    }

    @Test
    void throwsNotFoundForUnknownPayment() {
        Payment p = Payment.pending("A", "B", BigDecimal.ONE, "USD", null, NOW);
        when(repository.findById(p.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(p.getId())).isInstanceOf(PaymentNotFoundException.class);
    }
}
