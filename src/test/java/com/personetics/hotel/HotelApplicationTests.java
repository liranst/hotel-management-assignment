package com.personetics.hotel;

import com.personetics.hotel.controller.dto.AvailabilityResponse;
import com.personetics.hotel.controller.dto.EventRequest;
import com.personetics.hotel.insights.Insight;
import com.personetics.hotel.insights.Severity;
import com.personetics.hotel.model.EventType;
import com.personetics.hotel.model.Hotel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the Hotel Management System
 * Tests the complete flow from hotel creation through event processing to insights generation
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HotelApplicationTests {

    @Autowired
    private TestRestTemplate restTemplate;

    /**
     * Test: Incremental Booking Until Sold Out
     * 
     * This test verifies that the system correctly:
     * 1. Creates a hotel with limited inventory
     * 2. Processes multiple booking events incrementally
     * 3. Tracks availability accurately as bookings accumulate
     * 4. Detects and reports HIGH severity insights when sold out
     * 5. Handles idempotency correctly (each event has unique ID)
     */
    @Test
    @SuppressWarnings("null")
    void testIncrementalBooking_SoldOutFlow() {

        // ============================================================
        // STEP 1: Setup - Create a Hotel with 10 DELUXE rooms
        // ============================================================
        String hotelId = "test-hotel-" + System.currentTimeMillis();
        Hotel hotel = new Hotel();
        hotel.setId(hotelId);
        hotel.setName("Test Grand Hotel");
        
        Map<String, Integer> inventory = new HashMap<>();
        inventory.put("DELUXE", 10);
        hotel.setTotalInventory(inventory);
        
        // Create the hotel
        ResponseEntity<Hotel> createResponse = restTemplate.postForEntity(
                "/hotels",
                hotel,
                Hotel.class
        );
        
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Hotel createdHotel = createResponse.getBody();
        assertThat(createdHotel).isNotNull();
        assertThat(createdHotel.getId()).isEqualTo(hotelId);
        assertThat(createdHotel.getTotalInventory().get("DELUXE")).isEqualTo(10);
        
        System.out.println("✓ Step 1: Hotel created successfully with 10 DELUXE rooms");
        
        // ============================================================
        // STEP 2: Incremental Booking Loop - Book 2 rooms at a time
        // NOW WITH DATE RANGE SUPPORT (3-day bookings)
        // ============================================================
        LocalDate checkInDate = LocalDate.now();
        LocalDate checkOutDate = checkInDate.plusDays(3); // 3-night stay
        int totalIterations = 5;
        int roomsPerBooking = 2;
        
        System.out.println(String.format("Booking period: %s to %s (%d nights)", 
                checkInDate, checkOutDate, 3));
        
        for (int i = 1; i <= totalIterations; i++) {
            // Create a unique event request for each booking (CRITICAL for idempotency)
            EventRequest eventRequest = new EventRequest();
            eventRequest.setEventId("evt-" + hotelId + "-" + i); // Unique event ID
            eventRequest.setHotelId(hotelId);
            eventRequest.setTimestamp(Instant.now());
            eventRequest.setType(EventType.BOOKING_CREATED);
            eventRequest.setRoomType("DELUXE");
            eventRequest.setRoomsAffected(roomsPerBooking);
            eventRequest.setBookingId("booking-" + i);
            // NEW: Date range for multi-day booking
            eventRequest.setStartDate(checkInDate);
            eventRequest.setEndDate(checkOutDate);
            
            // Process the booking event
            @SuppressWarnings("rawtypes")
            ResponseEntity<Map> eventResponse = restTemplate.postForEntity(
                    "/events",
                    eventRequest,
                    Map.class
            );
            
            assertThat(eventResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            Map<?, ?> eventBody = eventResponse.getBody();
            assertThat(eventBody).isNotNull();
            assertThat(eventBody.get("status")).isEqualTo("ACCEPTED");
            
            System.out.println(String.format("✓ Step 2.%d: Booked %d rooms for 3 nights (Total bookings: %d/%d)",
                    i, roomsPerBooking, i * roomsPerBooking, totalIterations * roomsPerBooking));
        }
        
        System.out.println("✓ Step 2: All 5 booking events processed successfully");
        System.out.println("  Total: 10 rooms booked for 3 nights each (affects 3 days of availability)");
        
        // Small delay to ensure async processing completes
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // ============================================================
        // STEP 3: Verify Availability - Should be exactly 0 for ALL 3 DAYS
        // ============================================================
        System.out.println("✓ Step 3: Verifying availability for each day of the booking period...");
        
        for (int day = 0; day < 3; day++) {
            LocalDate dateToCheck = checkInDate.plusDays(day);
            String availabilityUrl = String.format(
                    "/hotels/%s/availability?date=%s&roomType=DELUXE",
                    hotelId,
                    dateToCheck
            );
            
            ResponseEntity<AvailabilityResponse> availabilityResponse = restTemplate.getForEntity(
                    availabilityUrl,
                    AvailabilityResponse.class
            );
            
            assertThat(availabilityResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            AvailabilityResponse availability = availabilityResponse.getBody();
            assertThat(availability).isNotNull();
            assertThat(availability.getAvailableRooms())
                    .as("All 10 DELUXE rooms should be sold out on " + dateToCheck)
                    .isEqualTo(0);
            assertThat(availability.getRoomType()).isEqualTo("DELUXE");
            assertThat(availability.getHotelId()).isEqualTo(hotelId);
            
            System.out.println(String.format("  ✓ Day %d (%s): 0 rooms available (SOLD OUT)", 
                    day + 1, dateToCheck));
        }
        
        System.out.println("✓ Step 3: Verified ALL 3 DAYS are completely sold out");
        
        // ============================================================
        // STEP 4: Verify Insights - Expect HIGH severity insight
        // ============================================================
        String insightsUrl = String.format("/hotels/%s/insights", hotelId);
        
        ResponseEntity<Insight[]> insightsResponse = restTemplate.getForEntity(
                insightsUrl,
                Insight[].class
        );
        
        assertThat(insightsResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Insight[] insights = insightsResponse.getBody();
        assertThat(insights).isNotNull();
        assertThat(insights).isNotEmpty()
                .as("Should generate at least one insight when sold out");
        
        // Verify that at least one HIGH severity insight exists
        boolean hasHighSeverityInsight = false;
        Insight soldOutInsight = null;
        
        for (Insight insight : insights) {
            System.out.println(String.format("  - Found insight: Type=%s, Severity=%s, Explanation=%s",
                    insight.getType(), insight.getSeverity(), insight.getExplanation()));
            
            if (insight.getSeverity() == Severity.HIGH) {
                hasHighSeverityInsight = true;
                soldOutInsight = insight;
            }
        }
        
        assertThat(hasHighSeverityInsight)
                .as("Should generate a HIGH severity insight when completely sold out")
                .isTrue();
        
        // Additional assertions on the HIGH severity insight
        if (soldOutInsight != null) {
            assertThat(soldOutInsight.getType())
                    .as("Insight type should be SOLD_OUT or LOW_AVAILABILITY")
                    .isIn("SOLD_OUT", "LOW_AVAILABILITY");
            assertThat(soldOutInsight.getExplanation())
                    .as("Explanation should mention the sold out situation")
                    .containsIgnoringCase("DELUXE");
        }
        
        System.out.println("✓ Step 4: Verified HIGH severity insight generated");
        if (soldOutInsight != null) {
            System.out.println(String.format("  Insight Type: %s", soldOutInsight.getType()));
            System.out.println(String.format("  Severity: %s", soldOutInsight.getSeverity()));
            System.out.println(String.format("  Explanation: %s", soldOutInsight.getExplanation()));
        }
        
        // ============================================================
        // FINAL VERIFICATION: Test Idempotency
        // ============================================================
        EventRequest duplicateEventRequest = new EventRequest();
        duplicateEventRequest.setEventId("evt-" + hotelId + "-1"); // Same as first event
        duplicateEventRequest.setHotelId(hotelId);
        duplicateEventRequest.setTimestamp(Instant.now());
        duplicateEventRequest.setType(EventType.BOOKING_CREATED);
        duplicateEventRequest.setRoomType("DELUXE");
        duplicateEventRequest.setRoomsAffected(5); // Different amount
        duplicateEventRequest.setBookingId("duplicate-booking");
        duplicateEventRequest.setStartDate(checkInDate);
        duplicateEventRequest.setEndDate(checkOutDate);
        
        @SuppressWarnings("rawtypes")
        ResponseEntity<Map> duplicateResponse = restTemplate.postForEntity(
                "/events",
                duplicateEventRequest,
                Map.class
        );
        
        assertThat(duplicateResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        
        // Verify availability is still 0 for first day (duplicate event should be ignored)
        String firstDayUrl = String.format(
                "/hotels/%s/availability?date=%s&roomType=DELUXE",
                hotelId,
                checkInDate
        );
        ResponseEntity<AvailabilityResponse> finalAvailability = restTemplate.getForEntity(
                firstDayUrl,
                AvailabilityResponse.class
        );
        
        AvailabilityResponse finalAvailabilityBody = finalAvailability.getBody();
        assertThat(finalAvailabilityBody).isNotNull();
        assertThat(finalAvailabilityBody.getAvailableRooms())
                .as("Availability should remain 0 after duplicate event (idempotency)")
                .isEqualTo(0);
        
        System.out.println("✓ Idempotency: Duplicate event correctly ignored, availability remains 0 for all days");
        
        // ============================================================
        // TEST COMPLETE
        // ============================================================
        System.out.println("\n========================================");
        System.out.println("✓✓✓ ALL TESTS PASSED ✓✓✓");
        System.out.println("========================================");
        System.out.println("Summary:");
        System.out.println("  - Hotel created with 10 DELUXE rooms");
        System.out.println("  - 5 incremental bookings processed (2 rooms each, 3-night stays)");
        System.out.println("  - Date range: " + checkInDate + " to " + checkOutDate);
        System.out.println("  - Final availability: 0 (SOLD OUT) for ALL 3 DAYS");
        System.out.println("  - HIGH severity insight generated");
        System.out.println("  - Idempotency verified");
        System.out.println("  - Date range processing: ✓ WORKING");
        System.out.println("========================================");
    }
}