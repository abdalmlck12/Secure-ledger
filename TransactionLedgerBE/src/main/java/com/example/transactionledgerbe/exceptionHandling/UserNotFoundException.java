
package com.example.transactionledgerbe.exceptionHandling;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String message) {
        super(message);
    }
}