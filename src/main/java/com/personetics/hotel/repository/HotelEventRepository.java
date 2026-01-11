package com.personetics.hotel.repository;

import com.personetics.hotel.model.HotelEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for HotelEvent entity
 * Provides CRUD operations and idempotency checks for event handling
 */
@Repository
public interface HotelEventRepository extends JpaRepository<HotelEvent, String> {
    
    /**
     * Check if an event with the given eventId already exists
     * Used for idempotency to prevent duplicate event processing
     * 
     * @param eventId the unique event identifier
     * @return true if event exists, false otherwise
     */
    boolean existsByEventId(String eventId);
}
