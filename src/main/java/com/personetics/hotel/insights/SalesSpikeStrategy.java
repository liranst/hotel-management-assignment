package com.personetics.hotel.insights;

import com.personetics.hotel.model.EventType;
import com.personetics.hotel.model.HotelEvent;
import com.personetics.hotel.repository.HotelEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Strategy to detect sales spikes based on booking event patterns
 * 
 * Analyzes recent booking events to identify unusual spikes in booking activity,
 * which could indicate high demand, successful marketing campaigns, or other
 * business opportunities.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SalesSpikeStrategy implements InsightStrategy {

    private static final int ANALYSIS_WINDOW_HOURS = 24;
    private static final int SPIKE_THRESHOLD = 5; // Number of bookings to consider a spike

    private final HotelEventRepository hotelEventRepository;

    @Override
    public List<Insight> generateInsights(String hotelId) {
        log.debug("Running SalesSpikeStrategy for hotel {}", hotelId);
        
        List<Insight> insights = new ArrayList<>();
        
        // Fetch all events for the hotel
        List<HotelEvent> allEvents = hotelEventRepository.findAll();
        
        // Filter events for this hotel
        List<HotelEvent> hotelEvents = allEvents.stream()
                .filter(event -> hotelId.equals(event.getHotelId()))
                .collect(Collectors.toList());
        
        if (hotelEvents.isEmpty()) {
            log.debug("No events found for hotel {}", hotelId);
            return insights;
        }
        
        // Analyze recent booking activity
        Instant now = Instant.now();
        Instant windowStart = now.minus(ANALYSIS_WINDOW_HOURS, ChronoUnit.HOURS);
        
        List<HotelEvent> recentBookings = hotelEvents.stream()
                .filter(event -> event.getType() == EventType.BOOKING_CREATED)
                .filter(event -> event.getTimestamp().isAfter(windowStart))
                .sorted(Comparator.comparing(HotelEvent::getTimestamp).reversed())
                .collect(Collectors.toList());
        
        if (recentBookings.size() >= SPIKE_THRESHOLD) {
            // Calculate total rooms booked
            int totalRoomsBooked = recentBookings.stream()
                    .mapToInt(event -> event.getRoomsAffected() != null ? event.getRoomsAffected() : 0)
                    .sum();
            
            // Group by room type to identify which types are popular
            Map<String, Long> bookingsByRoomType = recentBookings.stream()
                    .filter(event -> event.getRoomType() != null)
                    .collect(Collectors.groupingBy(
                            HotelEvent::getRoomType,
                            Collectors.counting()
                    ));
            
            Severity severity = determineSeverity(recentBookings.size());
            
            Map<String, Object> evidence = new HashMap<>();
            evidence.put("bookingCount", recentBookings.size());
            evidence.put("totalRoomsBooked", totalRoomsBooked);
            evidence.put("timeWindowHours", ANALYSIS_WINDOW_HOURS);
            evidence.put("bookingsByRoomType", bookingsByRoomType);
            evidence.put("recentBookingIds", recentBookings.stream()
                    .limit(5)
                    .map(HotelEvent::getBookingId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList()));
            
            String popularRoomTypes = bookingsByRoomType.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(3)
                    .map(e -> e.getKey() + " (" + e.getValue() + ")")
                    .collect(Collectors.joining(", "));
            
            Insight insight = Insight.builder()
                    .type("SALES_SPIKE")
                    .severity(severity)
                    .explanation(String.format(
                            "Detected a sales spike with %d bookings in the last %d hours, totaling %d rooms. " +
                            "Most popular room types: %s. " +
                            "Consider adjusting pricing strategy or preparing for high occupancy.",
                            recentBookings.size(), ANALYSIS_WINDOW_HOURS, totalRoomsBooked,
                            popularRoomTypes.isEmpty() ? "N/A" : popularRoomTypes))
                    .evidence(evidence)
                    .build();
            
            insights.add(insight);
            log.info("Generated SALES_SPIKE insight for hotel {} with {} recent bookings", 
                    hotelId, recentBookings.size());
        }
        
        // Also check for cancellation patterns
        List<HotelEvent> recentCancellations = hotelEvents.stream()
                .filter(event -> event.getType() == EventType.BOOKING_CANCELLED)
                .filter(event -> event.getTimestamp().isAfter(windowStart))
                .collect(Collectors.toList());
        
        if (recentCancellations.size() >= SPIKE_THRESHOLD) {
            int totalRoomsCancelled = recentCancellations.stream()
                    .mapToInt(event -> event.getRoomsAffected() != null ? event.getRoomsAffected() : 0)
                    .sum();
            
            Map<String, Object> evidence = new HashMap<>();
            evidence.put("cancellationCount", recentCancellations.size());
            evidence.put("totalRoomsCancelled", totalRoomsCancelled);
            evidence.put("timeWindowHours", ANALYSIS_WINDOW_HOURS);
            
            Insight insight = Insight.builder()
                    .type("CANCELLATION_SPIKE")
                    .severity(Severity.MEDIUM)
                    .explanation(String.format(
                            "High cancellation rate detected with %d cancellations in the last %d hours, " +
                            "affecting %d rooms. Investigate possible issues with service quality or external factors.",
                            recentCancellations.size(), ANALYSIS_WINDOW_HOURS, totalRoomsCancelled))
                    .evidence(evidence)
                    .build();
            
            insights.add(insight);
            log.info("Generated CANCELLATION_SPIKE insight for hotel {} with {} recent cancellations", 
                    hotelId, recentCancellations.size());
        }
        
        return insights;
    }
    
    /**
     * Determine severity based on number of bookings
     */
    private Severity determineSeverity(int bookingCount) {
        if (bookingCount >= 20) {
            return Severity.HIGH;
        } else if (bookingCount >= 10) {
            return Severity.MEDIUM;
        } else {
            return Severity.LOW;
        }
    }
}
