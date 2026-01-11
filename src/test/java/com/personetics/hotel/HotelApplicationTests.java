package com.personetics.hotel;

import com.personetics.hotel.controller.dto.AvailabilityResponse;
import com.personetics.hotel.insights.Insight;
import com.personetics.hotel.insights.Severity;
import com.personetics.hotel.model.EventType;
import com.personetics.hotel.model.Hotel;
import com.personetics.hotel.model.HotelEvent;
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
        System.out.println("hii");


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
        // ============================================================
        LocalDate bookingDate = LocalDate.now();
        int totalIterations = 5;
        int roomsPerBooking = 2;
        
        for (int i = 1; i <= totalIterations; i++) {
            // Create a unique event for each booking (CRITICAL for idempotency)
            HotelEvent event = new HotelEvent();
            event.setEventId("evt-" + hotelId + "-" + i); // Unique event ID
            event.setHotelId(hotelId);
            event.setTimestamp(Instant.now());
            event.setType(EventType.BOOKING_CREATED);
            event.setRoomType("DELUXE");
            event.setRoomsAffected(roomsPerBooking);
            event.setBookingId("booking-" + i);
            
            // Process the booking event
            @SuppressWarnings("rawtypes")
            ResponseEntity<Map> eventResponse = restTemplate.postForEntity(
                    "/events",
                    event,
                    Map.class
            );
            
            assertThat(eventResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            Map<?, ?> eventBody = eventResponse.getBody();
            assertThat(eventBody).isNotNull();
            assertThat(eventBody.get("status")).isEqualTo("ACCEPTED");
            
            System.out.println(String.format("✓ Step 2.%d: Booked %d rooms (Total so far: %d/%d)",
                    i, roomsPerBooking, i * roomsPerBooking, totalIterations * roomsPerBooking));
        }
        
        System.out.println("✓ Step 2: All 5 booking events processed successfully (10 rooms booked)");
        
        // Small delay to ensure async processing completes
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // ============================================================
        // STEP 3: Verify Availability - Should be exactly 0
        // ============================================================
        String availabilityUrl = String.format(
                "/hotels/%s/availability?date=%s&roomType=DELUXE",
                hotelId,
                bookingDate
        );
        
        ResponseEntity<AvailabilityResponse> availabilityResponse = restTemplate.getForEntity(
                availabilityUrl,
                AvailabilityResponse.class
        );
        
        assertThat(availabilityResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        AvailabilityResponse availability = availabilityResponse.getBody();
        assertThat(availability).isNotNull();
        assertThat(availability.getAvailableRooms())
                .as("All 10 DELUXE rooms should be sold out")
                .isEqualTo(0);
        assertThat(availability.getRoomType()).isEqualTo("DELUXE");
        assertThat(availability.getHotelId()).isEqualTo(hotelId);
        
        System.out.println("✓ Step 3: Verified availability is 0 (SOLD OUT)");
        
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
        HotelEvent duplicateEvent = new HotelEvent();
        duplicateEvent.setEventId("evt-" + hotelId + "-1"); // Same as first event
        duplicateEvent.setHotelId(hotelId);
        duplicateEvent.setTimestamp(Instant.now());
        duplicateEvent.setType(EventType.BOOKING_CREATED);
        duplicateEvent.setRoomType("DELUXE");
        duplicateEvent.setRoomsAffected(5); // Different amount
        duplicateEvent.setBookingId("duplicate-booking");
        
        @SuppressWarnings("rawtypes")
        ResponseEntity<Map> duplicateResponse = restTemplate.postForEntity(
                "/events",
                duplicateEvent,
                Map.class
        );
        
        assertThat(duplicateResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        
        // Verify availability is still 0 (duplicate event should be ignored)
        ResponseEntity<AvailabilityResponse> finalAvailability = restTemplate.getForEntity(
                availabilityUrl,
                AvailabilityResponse.class
        );
        
        AvailabilityResponse finalAvailabilityBody = finalAvailability.getBody();
        assertThat(finalAvailabilityBody).isNotNull();
        assertThat(finalAvailabilityBody.getAvailableRooms())
                .as("Availability should remain 0 after duplicate event (idempotency)")
                .isEqualTo(0);
        
        System.out.println("✓ Idempotency: Duplicate event correctly ignored, availability remains 0");
        
        // ============================================================
        // TEST COMPLETE
        // ============================================================
        System.out.println("\n========================================");
        System.out.println("✓✓✓ ALL TESTS PASSED ✓✓✓");
        System.out.println("========================================");
        System.out.println("Summary:");
        System.out.println("  - Hotel created with 10 DELUXE rooms");
        System.out.println("  - 5 incremental bookings processed (2 rooms each)");
        System.out.println("  - Final availability: 0 (SOLD OUT)");
        System.out.println("  - HIGH severity insight generated");
        System.out.println("  - Idempotency verified");
        System.out.println("========================================");
    }
}