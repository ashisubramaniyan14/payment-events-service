package io.github.ashisubramaniyan14.payments.domain;

public enum PaymentStatus {
    /** Accepted by the API, waiting for the risk check. */
    PENDING,
    /** Passed the risk check. */
    APPROVED,
    /** Failed a risk rule and needs manual review. */
    FLAGGED
}
