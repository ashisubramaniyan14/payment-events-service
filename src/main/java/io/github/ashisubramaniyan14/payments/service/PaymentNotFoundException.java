package io.github.ashisubramaniyan14.payments.service;

import java.util.UUID;

public class PaymentNotFoundException extends RuntimeException {

    public PaymentNotFoundException(UUID id) {
        super("No payment with id " + id);
    }
}
