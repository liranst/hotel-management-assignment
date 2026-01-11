package com.personetics.hotel.repository;

import com.personetics.hotel.model.Hotel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for Hotel entity
 * Provides standard CRUD operations for hotel management
 */
@Repository
public interface HotelRepository extends JpaRepository<Hotel, String> {
    
}
