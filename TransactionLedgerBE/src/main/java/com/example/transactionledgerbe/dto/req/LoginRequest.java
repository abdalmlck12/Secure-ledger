package com.example.transactionledgerbe.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(example = "abd@example.com")
        @NotBlank @Email @Size(max = 254)
        String email,

        @Schema(example = "abd#2026pass")
        @NotBlank @Size(max = 72 )   
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#])[A-Za-z\\d@$!%*?&#]{8,72}$",
                message = "Password must be 8-72 characters long, contain at least one uppercase letter, one lowercase letter, one digit, and one special character"
        )
        String password) {
}
