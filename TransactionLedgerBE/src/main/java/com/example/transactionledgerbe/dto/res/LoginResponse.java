package com.example.transactionledgerbe.dto.res;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds) {
}
