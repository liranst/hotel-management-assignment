package com.personetics.hotel.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Entity representing a hotel business event
 * Used for tracking all significant events in the system
 * 
 * Updated to support date ranges for bookings (check-in to check-out)
 */
@Entity
@Table(name = "hotel_events")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HotelEvent {

    @Id
    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(name = "hotel_id", nullable = false)
    private String hotelId;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private EventType type;

    @Column(name = "room_type")
    private String roomType;

    @Column(name = "rooms_affected")
    private Integer roomsAffected;

    @Column(name = "booking_id")
    private String bookingId;

    @Column(name = "price_change")
    private Double priceChange;

    @Column(name = "description")
    private String description;

    /**
     * Start date of the booking/block (check-in date)
     * For bookings and room blocks, this represents the first day affected
     */
    @Column(name = "start_date")
    private LocalDate startDate;

    /**
     * End date of the booking/block (check-out date)
     * For bookings and room blocks, this represents the day after the last night
     * (exclusive end date, following standard hotel industry convention)
     */
    @Column(name = "end_date")
    private LocalDate endDate;
}
