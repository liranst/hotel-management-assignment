package com.personetics.hotel.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Entity representing room availability for a specific hotel, date, and room type
 * Includes optimistic locking to handle concurrent updates safely
 */
@Entity
@Table(name = "room_availability", indexes = {
    @Index(name = "idx_hotel_date", columnList = "hotel_id, date"),
    @Index(name = "idx_hotel_room", columnList = "hotel_id, room_type")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomAvailability {

    @EmbeddedId
    private RoomAvailabilityId id;

    @Column(name = "available_rooms", nullable = false)
    private int availableRooms;

    @Version
    @Column(name = "version")
    private Long version;

    /**
     * Convenience constructor without version (auto-managed by JPA)
     */
    public RoomAvailability(RoomAvailabilityId id, int availableRooms) {
        this.id = id;
        this.availableRooms = availableRooms;
    }

    /**
     * Convenience constructor with individual ID fields
     */
    public RoomAvailability(String hotelId, java.time.LocalDate date, String roomType, int availableRooms) {
        this.id = new RoomAvailabilityId(hotelId, date, roomType);
        this.availableRooms = availableRooms;
    }
}
