package com.personetics.hotel.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO for availability query responses
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilityResponse {
    
    private String hotelId;
    private LocalDate date;
    private String roomType;
    private int availableRooms;
    private Long version;
}
