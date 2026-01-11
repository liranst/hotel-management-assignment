package com.personetics.hotel.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for event processing responses
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventResponse {
    
    private String eventId;
    private String status;
    private String message;
    
    public static EventResponse accepted(String eventId) {
        return new EventResponse(eventId, "ACCEPTED", "Event accepted for processing");
    }
    
    public static EventResponse duplicate(String eventId) {
        return new EventResponse(eventId, "DUPLICATE", "Event already processed (idempotent)");
    }
}
