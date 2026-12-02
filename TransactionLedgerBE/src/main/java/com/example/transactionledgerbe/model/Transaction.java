package com.example.transactionledgerbe.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;


@Entity
@Table(name = "transactions")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)

public class Transaction {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    private BigDecimal amount;

    private String currency;

    private String description;

    private String counterpartyIban;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private UUID idempotencyKey;

    private Instant createdAt;

    public Transaction(User user, UUID idempotencyKey, BigDecimal amount, String currency, String description,
                       String counterpartyIban, Instant createdAt) {
        this.user = user;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.counterpartyIban = counterpartyIban;
        this.createdAt = createdAt;
    }
}