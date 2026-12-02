package com.example.transactionledgerbe.dto.req;

import com.example.transactionledgerbe.validation.ValidCurrency;
import com.example.transactionledgerbe.validation.ValidIban;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateTransactionReq(

        @Schema(example = "250.00")
        @NotNull @Positive
        @DecimalMax(value = "1000000000", message = "Amount is too large")
        @Digits(integer = 10, fraction = 2, message = "Max 2 decimal places")
        BigDecimal amount,

        @Schema(example = "EUR")
        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$", message = "Use a 3-letter uppercase currency code")
        @ValidCurrency
        String currency,

        @Schema(example = "Invoice 2026-114")
        @NotBlank @Size(max = 140)
        String description,

        @Schema(example = "GB82WEST12345698765432")
        @NotBlank @ValidIban
        String counterpartyIban
) {
}
