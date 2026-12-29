package io.github.ashisubramaniyan14.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentRepository;
import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

/** End to end: REST -> PostgreSQL-compatible DB (H2) -> Kafka -> risk consumer -> DB + processed topic. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(kraft = true, partitions = 3, topics = {"payments.created", "payments.processed", "payments.created.DLT"})
class PaymentFlowIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PaymentRepository repository;
    @Autowired
    private EmbeddedKafkaBroker broker;

    private UUID submit(String from, String to, String amount) throws Exception {
        String body = """
                {"sourceAccount":"%s","destinationAccount":"%s","amount":%s,"currency":"USD"}
                """.formatted(from, to, amount);
        String location = mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    private PaymentStatus statusOf(UUID id) {
        return repository.findById(id).map(Payment::getStatus).orElseThrow();
    }

    @Test
    void approvesNormalPaymentAndPublishesDecision() throws Exception {
        UUID id = submit("INT-100", "INT-200", "250.00");

        await().atMost(TIMEOUT).until(() -> statusOf(id) == PaymentStatus.APPROVED);

        try (Consumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of("payments.processed"));
            List<ConsumerRecord<String, String>> seen = new ArrayList<>();
            await().atMost(TIMEOUT).until(() -> {
                consumer.poll(Duration.ofMillis(500)).forEach(seen::add);
                return seen.stream().anyMatch(r -> id.toString().equals(r.key()));
            });
            ConsumerRecord<String, String> decision = seen.stream().filter(r -> id.toString().equals(r.key())).findFirst().orElseThrow();
            assertThat(decision.value()).contains("\"status\":\"APPROVED\"");
        }
    }

    @Test
    void flagsPaymentAboveAmountLimit() throws Exception {
        UUID id = submit("INT-300", "INT-400", "25000.00");

        await().atMost(TIMEOUT).until(() -> statusOf(id) == PaymentStatus.FLAGGED);
        assertThat(repository.findById(id).orElseThrow().getRiskReason()).contains("exceeds limit");
    }

    @Test
    void flagsSixthPaymentFromSameAccountInVelocityWindow() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ids.add(submit("INT-500", "INT-600", "10.00"));
            Thread.sleep(5); // distinct created_at timestamps
        }

        await().atMost(TIMEOUT).until(() -> ids.stream().noneMatch(id -> statusOf(id) == PaymentStatus.PENDING));
        assertThat(ids.subList(0, 5)).allMatch(id -> statusOf(id) == PaymentStatus.APPROVED);
        assertThat(statusOf(ids.get(5))).isEqualTo(PaymentStatus.FLAGGED);
    }
}
