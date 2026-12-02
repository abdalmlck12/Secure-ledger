package com.example.transactionledgerbe.controller;

import com.example.transactionledgerbe.dto.req.CreateTransactionReq;
import com.example.transactionledgerbe.dto.res.PageResponse;
import com.example.transactionledgerbe.dto.req.TransactionFilter;
import com.example.transactionledgerbe.security.AuthenticatedUser;
import com.example.transactionledgerbe.service.TransactionCreationResult;
import com.example.transactionledgerbe.service.TransactionService;
import com.example.transactionledgerbe.dto.res.TransactionResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Create transactions and query the authenticated user's history.")
@SecurityRequirement(name = "bearerAuth")
public class TransactionController {

    private final TransactionService transactionService;

    @Operation(
            summary = "List the authenticated user's transactions",
            description = "Returns a page of transactions owned by the caller identified by the JWT. Supports "
                    + "pagination with page and size (default size 20), sorting by createdAt or amount (default "
                    + "createdAt descending), and optional filters: from/to dates (ISO yyyy-MM-dd, inclusive UTC "
                    + "days), currency, minAmount and maxAmount. The date and amount filter ranges must be valid.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The requested page of matching transactions."),
            @ApiResponse(responseCode = "400", description = "Invalid pagination or unsupported sort field."),
            @ApiResponse(responseCode = "401", description = "A valid bearer token is required."),
            @ApiResponse(responseCode = "422", description = "One or more filter values are invalid.")
    })
    @GetMapping
    public PageResponse<TransactionResponse> getTransactions(
            @AuthenticationPrincipal(expression = "id") UUID userId,
            @ParameterObject @Valid @ModelAttribute TransactionFilter filter,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)

            Pageable pageable
    ) {
        return transactionService.getTransactions(userId, filter, pageable);
    }

    @Operation(
            summary = "Create a transaction",
            description = "Creates a transaction for the authenticated user. Currency and IBAN values are normalized "
                    + "before storage. Reusing an idempotency key with the same request replays the original result; "
                    + "reusing it with a different request is rejected.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transaction created; the response body contains it."),
            @ApiResponse(responseCode = "200", description = "The matching earlier transaction was replayed. "
                    + "The response includes the Idempotent-Replayed: true header."),
            @ApiResponse(responseCode = "400", description = "The idempotency key is missing or malformed, or the "
                    + "request body is malformed."),
            @ApiResponse(responseCode = "401", description = "A valid bearer token is required."),
            @ApiResponse(responseCode = "409", description = "The idempotency key conflicts with a different request."),
            @ApiResponse(responseCode = "422", description = "One or more transaction fields are invalid.")
    })
    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
            @Parameter(description = "Client-generated UUID. Reuse this key when retrying the same logical request; "
                    + "a different payload with the same key returns 409.",
                    example = "6f1c3a52-5d0e-4c7a-9a64-0d2f0b8a1c11", required = true)
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody CreateTransactionReq request) {

        TransactionCreationResult result = transactionService.create(user.id(), idempotencyKey, request);
        TransactionResponse body = result.transaction();

        if (!result.created()) {
            return ResponseEntity.ok().header("Idempotent-Replayed", "true").body(body);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
