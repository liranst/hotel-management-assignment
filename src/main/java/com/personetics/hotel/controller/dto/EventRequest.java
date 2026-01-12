package com.personetics.hotel.controller.dto;

import com.personetics.hotel.model.EventType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * DTO for event processing requests
 * Supports date ranges for bookings (check-in to check-out)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventRequest {
    
    @NotNull(message = "Event ID is required")
    private String eventId;
    
    @NotNull(message = "Hotel ID is required")
    private String hotelId;
    
    private Instant timestamp;
    
    @NotNull(message = "Event type is required")
    private EventType type;
    
    private String roomType;
    
    private Integer roomsAffected;
    
    private String bookingId;
    
    private Double priceChange;
    
    private String description;
    
    /**
     * Start date (check-in date) - inclusive
     * Required for BOOKING_CREATED, BOOKING_CANCELLED, and ROOM_BLOCKED events
     */
    private LocalDate startDate;
    
    /**
     * End date (check-out date) - exclusive
     * Required for BOOKING_CREATED, BOOKING_CANCELLED, and ROOM_BLOCKED events
     * Must be after startDate
     */
    private LocalDate endDate;
    
    /**
     * Validate that the date range is valid
     */
    public boolean isDateRangeValid() {
        if (startDate == null || endDate == null) {
            return true; // Validation will be handled elsewhere
        }
        return endDate.isAfter(startDate);
    }
    
    /**
     * Check if this event type requires date range
     */
    public boolean requiresDateRange() {
        return type == EventType.BOOKING_CREATED 
            || type == EventType.BOOKING_CANCELLED 
            || type == EventType.ROOM_BLOCKED;
    }
}
