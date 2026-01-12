package com.personetics.hotel.service;

import java.time.LocalDate;

/**
 * Exception thrown when an event has an invalid date range
 */
public class InvalidDateRangeException extends RuntimeException {
    
    private final LocalDate startDate;
    private final LocalDate endDate;
    
    public InvalidDateRangeException(LocalDate startDate, LocalDate endDate) {
        super(String.format("Invalid date range: startDate (%s) must be before endDate (%s)", 
                startDate, endDate));
        this.startDate = startDate;
        this.endDate = endDate;
    }
    
    public InvalidDateRangeException(String message) {
        super(message);
        this.startDate = null;
        this.endDate = null;
    }
    
    public LocalDate getStartDate() {
        return startDate;
    }
    
    public LocalDate getEndDate() {
        return endDate;
    }
}
