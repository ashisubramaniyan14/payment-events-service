package io.github.ashisubramaniyan14.payments.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings bound from the {@code payments.*} keys in application.yml. */
@ConfigurationProperties(prefix = "payments")
public record PaymentProperties(Topics topics, Risk risk) {

    public record Topics(String created, String processed, int partitions) {
    }

    /**
     * Risk rules: payments above {@code maxAmount}, or more than {@code velocityLimit}
     * payments from one account inside {@code velocityWindow}, are flagged for review.
     */
    public record Risk(BigDecimal maxAmount, int velocityLimit, Duration velocityWindow) {
    }
}
