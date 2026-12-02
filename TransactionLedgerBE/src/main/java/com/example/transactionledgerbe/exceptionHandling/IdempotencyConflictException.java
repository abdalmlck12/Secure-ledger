package com.example.transactionledgerbe.exceptionHandling;


public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException() {
        super("This Idempotency-Key was already used with a different request");
    }
}
