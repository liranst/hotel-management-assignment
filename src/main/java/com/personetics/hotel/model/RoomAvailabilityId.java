package com.personetics.hotel.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Composite key for RoomAvailability entity
 * Combines hotelId, date, and roomType as a unique identifier
 */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomAvailabilityId implements Serializable {

    @Column(name = "hotel_id", nullable = false)
    private String hotelId;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "room_type", nullable = false)
    private String roomType;
}
