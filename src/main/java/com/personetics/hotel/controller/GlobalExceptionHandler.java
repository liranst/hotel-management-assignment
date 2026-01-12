package com.personetics.hotel.controller;

import com.personetics.hotel.controller.dto.ErrorResponse;
import com.personetics.hotel.service.ConcurrencyRetryException;
import com.personetics.hotel.service.InsufficientRoomAvailabilityException;
import com.personetics.hotel.service.InvalidDateRangeException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

/**
 * Global exception handler for REST API
 * Converts service exceptions to appropriate HTTP responses
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Handle insufficient room availability exceptions
     * Returns 409 CONFLICT
     */
    @ExceptionHandler(InsufficientRoomAvailabilityException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientAvailability(
            InsufficientRoomAvailabilityException ex, WebRequest request) {
        
        log.warn("Insufficient room availability: {}", ex.getMessage());
        
        ErrorResponse error = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "Insufficient Availability",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    /**
     * Handle concurrency retry exhaustion
     * Returns 503 SERVICE_UNAVAILABLE (temporary issue, client should retry)
     */
    @ExceptionHandler(ConcurrencyRetryException.class)
    public ResponseEntity<ErrorResponse> handleConcurrencyRetry(
            ConcurrencyRetryException ex, WebRequest request) {
        
        log.error("Concurrency retry exhausted: {}", ex.getMessage());
        
        ErrorResponse error = new ErrorResponse(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                "Concurrency Conflict",
                ex.getMessage() + ". Please retry the request.",
                request.getDescription(false).replace("uri=", "")
        );
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
    }

    /**
     * Handle invalid date range exceptions
     * Returns 400 BAD_REQUEST
     */
    @ExceptionHandler(com.personetics.hotel.service.InvalidDateRangeException.class)
    public ResponseEntity<ErrorResponse> handleInvalidDateRange(
            com.personetics.hotel.service.InvalidDateRangeException ex, WebRequest request) {
        
        log.warn("Invalid date range: {}", ex.getMessage());
        
        ErrorResponse error = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Invalid Date Range",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Handle illegal argument exceptions
     * Returns 400 BAD_REQUEST
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(
            IllegalArgumentException ex, WebRequest request) {
        
        log.warn("Invalid request: {}", ex.getMessage());
        
        ErrorResponse error = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Handle all other exceptions
     * Returns 500 INTERNAL_SERVER_ERROR
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneralException(
            Exception ex, WebRequest request) {
        
        log.error("Unexpected error: ", ex);
        
        ErrorResponse error = new ErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected error occurred. Please contact support.",
                request.getDescription(false).replace("uri=", "")
        );
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}
