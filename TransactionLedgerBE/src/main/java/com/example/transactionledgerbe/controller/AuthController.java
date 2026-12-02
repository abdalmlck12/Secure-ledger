package com.example.transactionledgerbe.controller;

import com.example.transactionledgerbe.dto.req.LoginRequest;
import com.example.transactionledgerbe.dto.res.LoginResponse;
import com.example.transactionledgerbe.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Sign in and obtain a bearer token for protected transaction endpoints.")
public class AuthController {

    private final AuthService authService;

    @Operation(
            summary = "Sign in",
            description = "Validate the supplied email and password and return a signed JWT. Include the token in the "
                    + "Authorization header as 'Bearer <token>' when calling protected endpoints. The response "
                    + "includes the token type and its lifetime in seconds.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credentials are valid; a bearer token is returned."),
            @ApiResponse(responseCode = "400", description = "The request body is malformed."),
            @ApiResponse(responseCode = "401", description = "The email or password is invalid."),
            @ApiResponse(responseCode = "422", description = "The email or password does not meet validation rules.")
    })
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}