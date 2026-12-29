package io.github.ashisubramaniyan14.payments.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic paymentsCreatedTopic(PaymentProperties props) {
        return TopicBuilder.name(props.topics().created()).partitions(props.topics().partitions()).replicas(1).build();
    }

    @Bean
    NewTopic paymentsProcessedTopic(PaymentProperties props) {
        return TopicBuilder.name(props.topics().processed()).partitions(props.topics().partitions()).replicas(1).build();
    }

    @Bean
    NewTopic paymentsCreatedDeadLetterTopic(PaymentProperties props) {
        return TopicBuilder.name(props.topics().created() + ".DLT").partitions(props.topics().partitions()).replicas(1).build();
    }

    /**
     * Retries a failed record 3 times, 1 second apart, then publishes it to
     * {@code <topic>.DLT} so one bad message cannot block its partition.
     * Spring Boot wires this bean into the listener container factory.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> template) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000L, 3L));
    }
}
