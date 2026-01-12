package com.personetics.hotel.controller;

import com.personetics.hotel.controller.dto.AvailabilityResponse;
import com.personetics.hotel.controller.dto.EventResponse;
import com.personetics.hotel.insights.Insight;
import com.personetics.hotel.insights.InsightService;
import com.personetics.hotel.model.Hotel;
import com.personetics.hotel.model.HotelEvent;
import com.personetics.hotel.model.RoomAvailability;
import com.personetics.hotel.service.HotelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * REST Controller for hotel management operations
 * Provides endpoints for event processing, availability queries, and hotel management
 */
@RestController
@RequestMapping
@RequiredArgsConstructor
@Slf4j
public class HotelController {

    private final HotelService hotelService;
    private final InsightService insightService;

    /**
     * Process a hotel event
     * POST /events
     * 
     * @param eventRequest the hotel event request with date range support
     * @return 202 ACCEPTED with event response
     */
    @PostMapping("/events")
    public ResponseEntity<EventResponse> processEvent(@RequestBody com.personetics.hotel.controller.dto.EventRequest eventRequest) {
        log.info("Received event: {} of type {} for hotel {}", 
                eventRequest.getEventId(), eventRequest.getType(), eventRequest.getHotelId());
        
        // Validate date range for events that require it
        if (eventRequest.requiresDateRange()) {
            if (eventRequest.getStartDate() == null || eventRequest.getEndDate() == null) {
                throw new IllegalArgumentException(
                    String.format("Event type %s requires both startDate and endDate", 
                    eventRequest.getType()));
            }
            if (!eventRequest.isDateRangeValid()) {
                throw new com.personetics.hotel.service.InvalidDateRangeException(
                    eventRequest.getStartDate(), eventRequest.getEndDate());
            }
        }
        
        // Convert DTO to entity
        HotelEvent event = new HotelEvent();
        event.setEventId(eventRequest.getEventId());
        event.setHotelId(eventRequest.getHotelId());
        event.setTimestamp(eventRequest.getTimestamp() != null ? 
                eventRequest.getTimestamp() : java.time.Instant.now());
        event.setType(eventRequest.getType());
        event.setRoomType(eventRequest.getRoomType());
        event.setRoomsAffected(eventRequest.getRoomsAffected());
        event.setBookingId(eventRequest.getBookingId());
        event.setPriceChange(eventRequest.getPriceChange());
        event.setDescription(eventRequest.getDescription());
        event.setStartDate(eventRequest.getStartDate());
        event.setEndDate(eventRequest.getEndDate());
        
        // Process the event
        hotelService.processEvent(event);
        
        EventResponse response = EventResponse.accepted(eventRequest.getEventId());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Get room availability for a specific hotel, date, and optionally room type
     * GET /hotels/{hotelId}/availability?date=2024-01-15&roomType=DOUBLE
     * 
     * @param hotelId the hotel identifier
     * @param date the date to check (required)
     * @param roomType the room type (optional)
     * @return availability information or 404 if not found
     */
    @GetMapping("/hotels/{hotelId}/availability")
    public ResponseEntity<?> getAvailability(
            @PathVariable String hotelId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String roomType) {
        
        log.debug("Availability query: hotelId={}, date={}, roomType={}", hotelId, date, roomType);

        if (roomType != null) {
            // Query for specific room type
            Optional<RoomAvailability> availability = hotelService.getAvailability(hotelId, date, roomType);
            
            if (availability.isPresent()) {
                RoomAvailability ra = availability.get();
                AvailabilityResponse response = new AvailabilityResponse(
                        ra.getId().getHotelId(),
                        ra.getId().getDate(),
                        ra.getId().getRoomType(),
                        ra.getAvailableRooms(),
                        ra.getVersion()
                );
                return ResponseEntity.ok(response);
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("No availability record found for the specified hotel, date, and room type");
            }
        } else {
            // Query for all room types on that date
            List<RoomAvailability> availabilities = hotelService.getAvailabilityRange(hotelId, date, date);
            
            if (availabilities.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("No availability records found for the specified hotel and date");
            }
            
            List<AvailabilityResponse> responses = availabilities.stream()
                    .map(ra -> new AvailabilityResponse(
                            ra.getId().getHotelId(),
                            ra.getId().getDate(),
                            ra.getId().getRoomType(),
                            ra.getAvailableRooms(),
                            ra.getVersion()
                    ))
                    .toList();
            
            return ResponseEntity.ok(responses);
        }
    }

    /**
     * Create or update a hotel
     * POST /hotels
     * 
     * @param hotel the hotel to create/update
     * @return the created/updated hotel
     */
    @PostMapping("/hotels")
    public ResponseEntity<Hotel> createHotel(@RequestBody Hotel hotel) {
        log.info("Creating/updating hotel: {}", hotel.getId());
        
        Hotel savedHotel = hotelService.saveHotel(hotel);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedHotel);
    }

    /**
     * Get all hotels
     * GET /hotels
     * 
     * @return list of all hotels
     */
    @GetMapping("/hotels")
    public ResponseEntity<List<Hotel>> getAllHotels() {
        log.debug("Fetching all hotels");
        
        List<Hotel> hotels = hotelService.getAllHotels();
        return ResponseEntity.ok(hotels);
    }

    /**
     * Get a specific hotel by ID
     * GET /hotels/{hotelId}
     * 
     * @param hotelId the hotel identifier
     * @return the hotel or 404 if not found
     */
    @GetMapping("/hotels/{hotelId}")
    public ResponseEntity<Hotel> getHotel(@PathVariable String hotelId) {
        log.debug("Fetching hotel: {}", hotelId);
        
        Optional<Hotel> hotel = hotelService.getHotel(hotelId);
        return hotel.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get all events (for testing/debugging)
     * GET /events
     * 
     * @return list of all events
     */
    @GetMapping("/events")
    public ResponseEntity<List<HotelEvent>> getAllEvents() {
        log.debug("Fetching all events");
        
        List<HotelEvent> events = hotelService.getAllEvents();
        return ResponseEntity.ok(events);
    }

    /**
     * Get business insights for a hotel
     * GET /hotels/{hotelId}/insights
     * 
     * Uses Strategy Pattern to generate insights from multiple strategies.
     * Each strategy analyzes different aspects of hotel operations.
     * 
     * @param hotelId the hotel identifier
     * @return list of insights generated by all registered strategies
     */
    @GetMapping("/hotels/{hotelId}/insights")
    public ResponseEntity<List<Insight>> getInsights(@PathVariable String hotelId) {
        log.info("Generating insights for hotel: {}", hotelId);
        
        List<Insight> insights = insightService.getInsights(hotelId);
        return ResponseEntity.ok(insights);
    }

    /**
     * Get list of registered insight strategies
     * GET /insights/strategies
     * 
     * Useful for monitoring and understanding which strategies are active
     * 
     * @return list of strategy names
     */
    @GetMapping("/insights/strategies")
    public ResponseEntity<List<String>> getRegisteredStrategies() {
        log.debug("Fetching registered insight strategies");
        
        List<String> strategies = insightService.getRegisteredStrategies();
        return ResponseEntity.ok(strategies);
    }
}
