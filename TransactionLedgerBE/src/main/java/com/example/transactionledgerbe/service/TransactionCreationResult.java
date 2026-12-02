package com.example.transactionledgerbe.service;

import com.example.transactionledgerbe.dto.res.TransactionResponse;

public record TransactionCreationResult(TransactionResponse transaction, boolean created) {
}
