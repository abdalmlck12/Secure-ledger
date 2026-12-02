package com.example.transactionledgerbe.dto.res;

import com.example.transactionledgerbe.model.Transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id, BigDecimal amount, String currency,
        String description, String counterpartyIban, Instant createdAt) {

    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getDescription(),
                transaction.getCounterpartyIban(),
                transaction.getCreatedAt()
        );
    }
}