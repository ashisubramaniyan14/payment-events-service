package io.github.ashisubramaniyan14.payments;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PaymentEventsApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentEventsApplication.class, args);
    }

    /** Injected instead of calling Instant.now() so tests can pin the time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
