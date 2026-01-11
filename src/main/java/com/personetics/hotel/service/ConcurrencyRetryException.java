package com.personetics.hotel.service;

/**
 * Exception thrown when optimistic locking retry attempts are exhausted
 */
public class ConcurrencyRetryException extends RuntimeException {
    
    private final int attempts;
    
    public ConcurrencyRetryException(int attempts, Throwable cause) {
        super(String.format("Failed to complete operation after %d retry attempts due to concurrent updates", 
              attempts), cause);
        this.attempts = attempts;
    }
    
    public int getAttempts() {
        return attempts;
    }
}
