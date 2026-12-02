package com.example.transactionledgerbe.exceptionHandling;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {


   @Override
protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request) {

    List<ErrorResponse.FieldViolation> violations = new ArrayList<>();

    for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
        String message = fe.isBindingFailure()
                ? "Invalid value"
                : fe.getDefaultMessage();

        violations.add(
                new ErrorResponse.FieldViolation(
                        fe.getField(),
                        String.valueOf(message)
                )
        );
    }

    ex.getBindingResult().getGlobalErrors().forEach(ge ->
            violations.add(
                    new ErrorResponse.FieldViolation(
                            "",
                            String.valueOf(ge.getDefaultMessage())
                    )
            )
    );

    int validationStatus = HttpStatus.UNPROCESSABLE_ENTITY.value();
    ErrorResponse body = new ErrorResponse(
            Instant.now(),
            validationStatus,
            reason(validationStatus),
            "One or more fields are invalid",
            violations
    );

    return ResponseEntity.status(validationStatus).headers(headers).body(body);
}

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            log.error("Server error", ex);
        }
        String message = (body instanceof ProblemDetail pd && pd.getDetail() != null)
                ? pd.getDetail()
                : "The request could not be processed";
        ErrorResponse response = new ErrorResponse(Instant.now(), statusCode.value(), reason(statusCode.value()), message);
        return ResponseEntity.status(statusCode).headers(headers).body(response);
    }


    @ExceptionHandler(InvalidSortException.class)
    public ResponseEntity<ErrorResponse> handleInvalidSort(InvalidSortException ex) {
        return build(400, ex.getMessage());
    }


    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return build(401, "Invalid email or password");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex) {
        return build(401, "Authentication is required");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(403, "You do not have access to this resource");
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(UserNotFoundException ex) {
        return build(404, ex.getMessage());
    }


    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ErrorResponse> handleIdempotencyConflict(IdempotencyConflictException ex) {
        return build(409, ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation", ex);   
        return build(409, "The request conflicts with existing data");
    }


    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return build(500, "An unexpected error occurred");
    }


    private static ResponseEntity<ErrorResponse> build(int status, String message) {
        return ResponseEntity.status(HttpStatusCode.valueOf(status))
                .body(new ErrorResponse(Instant.now(), status, reason(status), message));
    }

    private static String reason(int status) {
        HttpStatus resolved = HttpStatus.resolve(status);
        return resolved != null ? resolved.getReasonPhrase() : "Error";
    }
}
