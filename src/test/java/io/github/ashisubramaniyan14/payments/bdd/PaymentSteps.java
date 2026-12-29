package io.github.ashisubramaniyan14.payments.bdd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.github.ashisubramaniyan14.payments.domain.Payment;
import io.github.ashisubramaniyan14.payments.domain.PaymentRepository;
import io.github.ashisubramaniyan14.payments.domain.PaymentStatus;

/** Step definitions; Cucumber creates a new instance for every scenario. */
public class PaymentSteps {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PaymentRepository repository;
    @Autowired
    private ObjectMapper json;

    private MvcResult lastResponse;
    private String lastBody;

    private MvcResult send(String from, String to, BigDecimal amount, String currency, String idempotencyKey) throws Exception {
        lastBody = """
                {"sourceAccount":"%s","destinationAccount":"%s","amount":%s,"currency":"%s"}
                """.formatted(from, to, amount.toPlainString(), currency);
        return sendBody(lastBody, idempotencyKey);
    }

    private MvcResult sendBody(String body, String idempotencyKey) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/payments").contentType(MediaType.APPLICATION_JSON).content(body);
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        lastResponse = mvc.perform(request).andReturn();
        return lastResponse;
    }

    @When("account {string} sends {bigdecimal} {word} to account {string}")
    public void accountSends(String from, BigDecimal amount, String currency, String to) throws Exception {
        send(from, to, amount, currency, null);
    }

    @Given("account {string} sent {bigdecimal} {word} to account {string} with idempotency key {string}")
    public void accountSentWithKey(String from, BigDecimal amount, String currency, String to, String key) throws Exception {
        MvcResult first = send(from, to, amount, currency, key);
        assertThat(first.getResponse().getStatus()).isEqualTo(201);
    }

    @When("the same request is sent again with idempotency key {string}")
    public void sameRequestAgain(String key) throws Exception {
        sendBody(lastBody, key);
    }

    @Then("the API responds with status {int}")
    public void apiRespondsWith(int expected) {
        assertThat(lastResponse.getResponse().getStatus()).isEqualTo(expected);
    }

    @Then("the payment is eventually {string}")
    public void paymentIsEventually(String expected) throws Exception {
        JsonNode body = json.readTree(lastResponse.getResponse().getContentAsString());
        UUID id = UUID.fromString(body.get("id").asText());
        PaymentStatus target = PaymentStatus.valueOf(expected);
        await().atMost(Duration.ofSeconds(30))
                .until(() -> repository.findById(id).map(Payment::getStatus).orElseThrow() == target);
    }

    @Then("account {string} has exactly {int} payment(s)")
    public void accountHasPayments(String account, int expected) {
        assertThat(repository.findTop50BySourceAccountOrderByCreatedAtDesc(account)).hasSize(expected);
    }
}
