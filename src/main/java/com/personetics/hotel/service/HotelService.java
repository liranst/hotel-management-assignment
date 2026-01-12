package com.personetics.hotel.service;

import com.personetics.hotel.model.*;
import com.personetics.hotel.repository.HotelEventRepository;
import com.personetics.hotel.repository.HotelRepository;
import com.personetics.hotel.repository.RoomAvailabilityRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Service class for hotel management business logic
 * Handles event processing with idempotency and concurrency control
 */
@Service
@Slf4j
public class HotelService {

    private static final int MAX_RETRY_ATTEMPTS = 3;

    private final HotelRepository hotelRepository;
    private final HotelEventRepository hotelEventRepository;
    private final RoomAvailabilityRepository roomAvailabilityRepository;

    public HotelService(HotelRepository hotelRepository,
                       HotelEventRepository hotelEventRepository,
                       RoomAvailabilityRepository roomAvailabilityRepository) {
        this.hotelRepository = hotelRepository;
        this.hotelEventRepository = hotelEventRepository;
        this.roomAvailabilityRepository = roomAvailabilityRepository;
    }

    /**
     * Process a hotel event with idempotency check and optimistic locking
     * 
     * @param event the hotel event to process
     * @throws InsufficientRoomAvailabilityException if rooms are not available
     * @throws ConcurrencyRetryException if retry attempts are exhausted
     */
    @Transactional
    public void processEvent(HotelEvent event) {
        // Idempotency check
        if (hotelEventRepository.existsByEventId(event.getEventId())) {
            log.info("Event {} already processed. Skipping due to idempotency.", event.getEventId());
            return;
        }

        // Save the event
        hotelEventRepository.save(event);
        log.debug("Saved event: {}", event.getEventId());

        // Process the event with retry logic for optimistic locking
        processEventWithRetry(event, MAX_RETRY_ATTEMPTS);
    }

    /**
     * Process event with retry mechanism for handling optimistic locking conflicts
     */
    private void processEventWithRetry(HotelEvent event, int remainingAttempts) {
        try {
            updateRoomAvailability(event);
        } catch (ObjectOptimisticLockingFailureException e) {
            if (remainingAttempts > 1) {
                log.warn("Optimistic locking conflict for event {}. Retrying... ({} attempts remaining)",
                        event.getEventId(), remainingAttempts - 1);
                processEventWithRetry(event, remainingAttempts - 1);
            } else {
                log.error("Exhausted retry attempts for event {} due to optimistic locking conflicts",
                        event.getEventId());
                throw new ConcurrencyRetryException(MAX_RETRY_ATTEMPTS, e);
            }
        }
    }

    /**
     * Update room availability based on event type
     * Now supports date ranges for bookings (check-in to check-out)
     */
    private void updateRoomAvailability(HotelEvent event) {
        // Extract necessary fields from event
        String hotelId = event.getHotelId();
        String roomType = event.getRoomType();
        Integer roomsAffected = event.getRoomsAffected();

        if (roomType == null || roomsAffected == null) {
            log.warn("Event {} missing roomType or roomsAffected. Skipping availability update.", 
                    event.getEventId());
            return;
        }

        // Handle events that don't require date range (e.g., PRICE_CHANGED)
        if (event.getType() == EventType.PRICE_CHANGED) {
            log.debug("PRICE_CHANGED: No availability update needed for event {}", event.getEventId());
            return;
        }

        // Validate date range for booking/blocking events
        LocalDate startDate = event.getStartDate();
        LocalDate endDate = event.getEndDate();

        if (startDate == null || endDate == null) {
            // Fallback to timestamp for backward compatibility
            log.warn("Event {} missing date range. Using timestamp as single date.", event.getEventId());
            startDate = event.getTimestamp().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            endDate = startDate.plusDays(1); // Single day booking
        }

        // Validate date range
        if (!endDate.isAfter(startDate)) {
            throw new InvalidDateRangeException(startDate, endDate);
        }

        log.info("Processing event {} for date range: {} to {} ({} days)",
                event.getEventId(), startDate, endDate, 
                java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate));

        // Iterate through date range [startDate, endDate) - endDate is exclusive
        LocalDate currentDate = startDate;
        int daysProcessed = 0;

        while (currentDate.isBefore(endDate)) {
            updateRoomAvailabilityForDate(event, hotelId, roomType, roomsAffected, currentDate);
            currentDate = currentDate.plusDays(1);
            daysProcessed++;
        }

        log.info("Completed processing event {} across {} days", event.getEventId(), daysProcessed);
    }

    /**
     * Update room availability for a single date
     * Helper method extracted to handle date range iteration
     */
    private void updateRoomAvailabilityForDate(HotelEvent event, String hotelId, 
                                                String roomType, int roomsAffected, LocalDate date) {
        // Fetch or create room availability record
        RoomAvailabilityId availabilityId = new RoomAvailabilityId(hotelId, date, roomType);
        RoomAvailability availability = roomAvailabilityRepository
                .findById(availabilityId)
                .orElseGet(() -> {
                    // If no record exists, initialize with hotel's total inventory
                    Hotel hotel = hotelRepository.findById(hotelId)
                            .orElseThrow(() -> new IllegalArgumentException("Hotel not found: " + hotelId));
                    Integer totalInventory = hotel.getRoomTypeInventory(roomType);
                    if (totalInventory == null) {
                        throw new IllegalArgumentException(
                                String.format("Room type %s not found in hotel %s inventory", roomType, hotelId));
                    }
                    return new RoomAvailability(availabilityId, totalInventory);
                });

        // Update availability based on event type
        int currentAvailability = availability.getAvailableRooms();
        int newAvailability = currentAvailability;

        switch (event.getType()) {
            case BOOKING_CREATED:
                newAvailability = currentAvailability - roomsAffected;
                if (newAvailability < 0) {
                    throw new InsufficientRoomAvailabilityException(
                            hotelId, roomType, roomsAffected, currentAvailability);
                }
                log.debug("BOOKING_CREATED: Hotel {}, RoomType {}, Date {}, {} -> {} available",
                        hotelId, roomType, date, currentAvailability, newAvailability);
                break;

            case BOOKING_CANCELLED:
                newAvailability = currentAvailability + roomsAffected;
                log.debug("BOOKING_CANCELLED: Hotel {}, RoomType {}, Date {}, {} -> {} available",
                        hotelId, roomType, date, currentAvailability, newAvailability);
                break;

            case ROOM_BLOCKED:
                newAvailability = currentAvailability - roomsAffected;
                if (newAvailability < 0) {
                    throw new InsufficientRoomAvailabilityException(
                            hotelId, roomType, roomsAffected, currentAvailability);
                }
                log.debug("ROOM_BLOCKED: Hotel {}, RoomType {}, Date {}, {} -> {} available",
                        hotelId, roomType, date, currentAvailability, newAvailability);
                break;

            default:
                log.warn("Unknown event type {} for event {} on date {}", 
                        event.getType(), event.getEventId(), date);
                return;
        }

        availability.setAvailableRooms(newAvailability);
        roomAvailabilityRepository.save(availability);
        log.trace("Updated availability for hotel {}, room type {}, date {}: {} rooms available",
                hotelId, roomType, date, newAvailability);
    }

    /**
     * Get room availability for a specific hotel, date, and room type
     * 
     * @param hotelId the hotel identifier
     * @param date the date to check
     * @param roomType the room type
     * @return Optional containing the availability if found
     */
    @Transactional(readOnly = true)
    public Optional<RoomAvailability> getAvailability(String hotelId, LocalDate date, String roomType) {
        return roomAvailabilityRepository.findByHotelIdAndDateAndRoomType(hotelId, date, roomType);
    }

    /**
     * Get room availability for a hotel across a date range
     * Useful for insights and analytics
     * 
     * @param hotelId the hotel identifier
     * @param startDate the start date (inclusive)
     * @param endDate the end date (inclusive)
     * @return List of availability records
     */
    @Transactional(readOnly = true)
    public List<RoomAvailability> getAvailabilityRange(String hotelId, LocalDate startDate, LocalDate endDate) {
        return roomAvailabilityRepository.findByHotelIdAndDateBetween(hotelId, startDate, endDate);
    }

    /**
     * Get all hotels
     * 
     * @return List of all hotels
     */
    @Transactional(readOnly = true)
    public List<Hotel> getAllHotels() {
        return hotelRepository.findAll();
    }

    /**
     * Get a specific hotel by ID
     * 
     * @param hotelId the hotel identifier
     * @return Optional containing the hotel if found
     */
    @Transactional(readOnly = true)
    public Optional<Hotel> getHotel(String hotelId) {
        return hotelRepository.findById(hotelId);
    }

    /**
     * Create or update a hotel
     * 
     * @param hotel the hotel to save
     * @return the saved hotel
     */
    @Transactional
    public Hotel saveHotel(Hotel hotel) {
        return hotelRepository.save(hotel);
    }

    /**
     * Get all events for a specific hotel
     * 
     * @return List of all events
     */
    @Transactional(readOnly = true)
    public List<HotelEvent> getAllEvents() {
        return hotelEventRepository.findAll();
    }
}
