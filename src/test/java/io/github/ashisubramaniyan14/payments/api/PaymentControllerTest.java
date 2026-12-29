package io.github.ashisubramaniyan14.payments.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.service.InvalidPaymentException;
import io.github.ashisubramaniyan14.payments.service.PaymentNotFoundException;
import io.github.ashisubramaniyan14.payments.service.PaymentService;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    private static final String VALID_BODY = """
            {"sourceAccount":"ACC-1","destinationAccount":"ACC-2","amount":125.50,"currency":"USD"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PaymentService service;

    private static Payment payment(String key) {
        return Payment.pending("ACC-1", "ACC-2", new BigDecimal("125.50"), "USD", key, Instant.parse("2027-01-15T10:00:00Z"));
    }

    @Test
    void returns201AndLocationForNewPayment() throws Exception {
        Payment p = payment(null);
        when(service.create(any(), isNull())).thenReturn(new PaymentService.CreateResult(p, true));

        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/payments/" + p.getId()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(125.50));
    }

    @Test
    void returns200ForRepeatedIdempotencyKey() throws Exception {
        Payment p = payment("key-1");
        when(service.create(any(), eq("key-1"))).thenReturn(new PaymentService.CreateResult(p, false));

        mvc.perform(post("/api/v1/payments").header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(p.getId().toString()));
    }

    @Test
    void returns400WithFieldErrorsForInvalidRequest() throws Exception {
        String body = """
                {"sourceAccount":"","destinationAccount":"ACC-2","amount":-5,"currency":"usd"}
                """;

        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.sourceAccount").exists())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.currency").exists());
    }

    @Test
    void returns422ForBusinessRuleViolation() throws Exception {
        when(service.create(any(), isNull())).thenThrow(new InvalidPaymentException("Source and destination accounts must be different"));

        mvc.perform(post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Invalid payment"));
    }

    @Test
    void returns404ForUnknownPayment() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.get(id)).thenThrow(new PaymentNotFoundException(id));

        mvc.perform(get("/api/v1/payments/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Payment not found"));
    }
}
