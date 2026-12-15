
package com.kashish.bank.exception;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(
            ResponseStatusException exception) {

        HttpStatus status = HttpStatus.valueOf(
                exception.getStatusCode().value());

        logger.warn("Request failed: {} - {}",
                status.value(), exception.getReason());

        return ResponseEntity.status(status).body(Map.of(
                "status", status.name(),
                "message", exception.getReason() != null
                        ? exception.getReason()
                        : "Request failed."
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleInvalidJson(
            HttpMessageNotReadableException exception) {

        logger.warn("Invalid JSON request: {}", exception.getMessage());

        return ResponseEntity.badRequest().body(Map.of(
                "status", "BAD_REQUEST",
                "message", "Invalid or malformed request body."
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(
            IllegalArgumentException exception) {

        logger.warn("Invalid request: {}", exception.getMessage());

        return ResponseEntity.badRequest().body(Map.of(
                "status", "BAD_REQUEST",
                "message", exception.getMessage() != null
                        ? exception.getMessage()
                        : "Invalid request parameters."
        ));
    }

    @ExceptionHandler(DuplicateTransactionException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateTransaction(
            DuplicateTransactionException exception) {

        logger.warn("Duplicate transaction: {}", exception.getMessage());

        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "status", "REJECTED",
                "message", exception.getMessage()
        ));
    }

    @ExceptionHandler(BankingException.class)
    public ResponseEntity<Map<String, String>> handleBankingException(
            BankingException exception) {

        logger.warn("Banking operation failed: {}", exception.getMessage());

        return ResponseEntity.unprocessableEntity().body(Map.of(
                "status", "FAILED",
                "message", exception.getMessage()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpectedException(
            Exception exception) {

        logger.error("Unexpected server error occurred.", exception);

        return ResponseEntity.status(
                HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "status", "ERROR",
                "message", "An unexpected server error occurred."
        ));
    }
}
