package com.personetics.hotel.repository;

import com.personetics.hotel.model.RoomAvailability;
import com.personetics.hotel.model.RoomAvailabilityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for RoomAvailability entity
 * Provides efficient lookups for room availability management
 */
@Repository
public interface RoomAvailabilityRepository extends JpaRepository<RoomAvailability, RoomAvailabilityId> {
    
    /**
     * Find room availability by composite key fields
     * Useful for checking availability for a specific hotel, date, and room type
     * 
     * @param hotelId the hotel identifier
     * @param date the specific date
     * @param roomType the room type
     * @return Optional containing the RoomAvailability if found
     */
    Optional<RoomAvailability> findByIdHotelIdAndIdDateAndIdRoomType(
        String hotelId, 
        LocalDate date, 
        String roomType
    );
    
    /**
     * Find all room availabilities for a hotel within a date range
     * Used for insights and analytics across multiple days
     * 
     * @param hotelId the hotel identifier
     * @param startDate the start date (inclusive)
     * @param endDate the end date (inclusive)
     * @return List of RoomAvailability records matching the criteria
     */
    List<RoomAvailability> findByIdHotelIdAndIdDateBetween(
        String hotelId, 
        LocalDate startDate, 
        LocalDate endDate
    );
    
    /**
     * Alternative method name for finding by composite key fields
     * Spring Data JPA supports both naming conventions
     */
    default Optional<RoomAvailability> findByHotelIdAndDateAndRoomType(
        String hotelId, 
        LocalDate date, 
        String roomType
    ) {
        return findByIdHotelIdAndIdDateAndIdRoomType(hotelId, date, roomType);
    }
    
    /**
     * Alternative method name for finding by date range
     * Provides cleaner API for service layer
     */
    default List<RoomAvailability> findByHotelIdAndDateBetween(
        String hotelId, 
        LocalDate startDate, 
        LocalDate endDate
    ) {
        return findByIdHotelIdAndIdDateBetween(hotelId, startDate, endDate);
    }
}
