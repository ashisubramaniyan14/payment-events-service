package io.github.ashisubramaniyan14.payments.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(name = "payments",
        indexes = @Index(name = "idx_payments_source_created", columnList = "source_account, created_at"),
        uniqueConstraints = @UniqueConstraint(name = "uk_payments_idempotency_key", columnNames = "idempotency_key"))
public class Payment {

    @Id
    private UUID id;

    @Column(name = "source_account", nullable = false, length = 34)
    private String sourceAccount;

    @Column(name = "destination_account", nullable = false, length = 34)
    private String destinationAccount;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private PaymentStatus status;

    @Column(name = "risk_reason", length = 200)
    private String riskReason;

    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic locking; a null version also tells Spring Data the entity is new. */
    @Version
    private Long version;

    protected Payment() {
        // for JPA
    }

    public static Payment pending(String sourceAccount, String destinationAccount, BigDecimal amount,
                                  String currency, String idempotencyKey, Instant now) {
        Payment p = new Payment();
        p.id = UUID.randomUUID();
        p.sourceAccount = sourceAccount;
        p.destinationAccount = destinationAccount;
        p.amount = amount;
        p.currency = currency;
        p.idempotencyKey = idempotencyKey;
        p.status = PaymentStatus.PENDING;
        p.createdAt = now;
        p.updatedAt = now;
        return p;
    }

    /** Records the risk decision. A payment can only be decided once. */
    public void decide(PaymentStatus decision, String reason, Instant now) {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalStateException("Payment " + id + " was already decided: " + status);
        }
        if (decision == PaymentStatus.PENDING) {
            throw new IllegalArgumentException("A decision must be APPROVED or FLAGGED");
        }
        this.status = decision;
        this.riskReason = reason;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getSourceAccount() {
        return sourceAccount;
    }

    public String getDestinationAccount() {
        return destinationAccount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getRiskReason() {
        return riskReason;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
