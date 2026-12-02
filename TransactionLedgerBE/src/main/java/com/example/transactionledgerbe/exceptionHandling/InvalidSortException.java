package com.example.transactionledgerbe.exceptionHandling;

public class InvalidSortException extends RuntimeException{
    public InvalidSortException(String message) {

        super("Cannot sort by '" + message + "'. Allowed: createdAt, amount");

    }
}
