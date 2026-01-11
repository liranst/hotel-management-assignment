package com.personetics.hotel.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Entity representing a hotel with its basic information and room inventory
 */
@Entity
@Table(name = "hotels")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Hotel {

    @Id
    @Column(name = "id", nullable = false, unique = true)
    private String id;

    @Column(name = "name", nullable = false)
    private String name;

    /**
     * Map of room types to their total inventory count
     * Key: Room type (e.g., "SINGLE", "DOUBLE", "SUITE")
     * Value: Total number of rooms of that type
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
        name = "hotel_inventory",
        joinColumns = @JoinColumn(name = "hotel_id")
    )
    @MapKeyColumn(name = "room_type")
    @Column(name = "total_rooms")
    private Map<String, Integer> totalInventory = new HashMap<>();

    /**
     * Convenience method to add or update room type inventory
     */
    public void setRoomTypeInventory(String roomType, Integer count) {
        if (this.totalInventory == null) {
            this.totalInventory = new HashMap<>();
        }
        this.totalInventory.put(roomType, count);
    }

    /**
     * Convenience method to get inventory for a specific room type
     */
    public Integer getRoomTypeInventory(String roomType) {
        return this.totalInventory != null ? this.totalInventory.get(roomType) : 0;
    }
}
