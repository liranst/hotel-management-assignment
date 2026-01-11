package com.personetics.hotel.service;

/**
 * Exception thrown when attempting to book or block rooms that are not available
 */
public class InsufficientRoomAvailabilityException extends RuntimeException {
    
    private final String hotelId;
    private final String roomType;
    private final int requestedRooms;
    private final int availableRooms;
    
    public InsufficientRoomAvailabilityException(String hotelId, String roomType, 
                                                 int requestedRooms, int availableRooms) {
        super(String.format("Insufficient availability for hotel %s, room type %s. " +
                          "Requested: %d, Available: %d", 
                          hotelId, roomType, requestedRooms, availableRooms));
        this.hotelId = hotelId;
        this.roomType = roomType;
        this.requestedRooms = requestedRooms;
        this.availableRooms = availableRooms;
    }
    
    public String getHotelId() {
        return hotelId;
    }
    
    public String getRoomType() {
        return roomType;
    }
    
    public int getRequestedRooms() {
        return requestedRooms;
    }
    
    public int getAvailableRooms() {
        return availableRooms;
    }
}
