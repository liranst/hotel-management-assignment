package com.personetics.hotel.insights;

import com.personetics.hotel.model.Hotel;
import com.personetics.hotel.model.RoomAvailability;
import com.personetics.hotel.repository.HotelRepository;
import com.personetics.hotel.repository.RoomAvailabilityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Strategy to detect low availability situations
 * 
 * Analyzes room availability over the next 7 days and generates insights
 * when any room type falls below 20% of total inventory.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LowAvailabilityStrategy implements InsightStrategy {

    private static final double LOW_AVAILABILITY_THRESHOLD = 0.20; // 20%
    private static final int FORECAST_DAYS = 30;

    private final RoomAvailabilityRepository roomAvailabilityRepository;
    private final HotelRepository hotelRepository;

    @Override
    public List<Insight> generateInsights(String hotelId) {
        log.debug("Running LowAvailabilityStrategy for hotel {}", hotelId);
        
        List<Insight> insights = new ArrayList<>();
        
        // Fetch hotel to get total inventory
        Optional<Hotel> hotelOpt = hotelRepository.findById(hotelId);
        if (hotelOpt.isEmpty()) {
            log.warn("Hotel {} not found, skipping LowAvailabilityStrategy", hotelId);
            return insights;
        }
        
        Hotel hotel = hotelOpt.get();
        Map<String, Integer> totalInventory = hotel.getTotalInventory();
        
        if (totalInventory == null || totalInventory.isEmpty()) {
            log.warn("Hotel {} has no inventory configured", hotelId);
            return insights;
        }
        
        // Analyze availability for the next FORECAST_DAYS
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(FORECAST_DAYS);
        
        List<RoomAvailability> availabilities = roomAvailabilityRepository
                .findByHotelIdAndDateBetween(hotelId, today, endDate);
        
        // Group by room type to analyze each type
        Map<String, List<RoomAvailability>> byRoomType = new HashMap<>();
        for (RoomAvailability availability : availabilities) {
            String roomType = availability.getId().getRoomType();
            byRoomType.computeIfAbsent(roomType, k -> new ArrayList<>()).add(availability);
        }
        
        // Check each room type for low availability
        for (Map.Entry<String, Integer> entry : totalInventory.entrySet()) {
            String roomType = entry.getKey();
            int totalRooms = entry.getValue();
            
            List<RoomAvailability> roomAvailabilities = byRoomType.getOrDefault(roomType, new ArrayList<>());
            
            // Find the minimum availability in the forecast period
            Integer minAvailable = null;
            LocalDate minDate = null;
            
            for (RoomAvailability ra : roomAvailabilities) {
                if (minAvailable == null || ra.getAvailableRooms() < minAvailable) {
                    minAvailable = ra.getAvailableRooms();
                    minDate = ra.getId().getDate();
                }
            }
            
            // If we have data and it's below threshold
            if (minAvailable != null) {
                double availabilityPercentage = (double) minAvailable / totalRooms;
                
                if (availabilityPercentage < LOW_AVAILABILITY_THRESHOLD) {
                    Severity severity = determineSeverity(availabilityPercentage);
                    
                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("roomType", roomType);
                    evidence.put("date", minDate);
                    evidence.put("availableRooms", minAvailable);
                    evidence.put("totalRooms", totalRooms);
                    evidence.put("availabilityPercentage", Math.round(availabilityPercentage * 100));
                    evidence.put("threshold", Math.round(LOW_AVAILABILITY_THRESHOLD * 100));
                    
                    Insight insight = Insight.builder()
                            .type("LOW_AVAILABILITY")
                            .severity(severity)
                            .explanation(String.format(
                                    "Room type '%s' has low availability on %s with only %d/%d rooms available (%.0f%%). " +
                                    "Consider implementing dynamic pricing or promotional strategies.",
                                    roomType, minDate, minAvailable, totalRooms, availabilityPercentage * 100))
                            .evidence(evidence)
                            .build();
                    
                    insights.add(insight);
                    log.info("Generated LOW_AVAILABILITY insight for hotel {}, room type {} on {}", 
                            hotelId, roomType, minDate);
                }
            }
        }
        
        return insights;
    }
    
    /**
     * Determine severity based on availability percentage
     */
    private Severity determineSeverity(double availabilityPercentage) {
        if (availabilityPercentage < 0.05) {
            return Severity.HIGH;
        } else if (availabilityPercentage < 0.10) {
            return Severity.MEDIUM;
        } else {
            return Severity.LOW;
        }
    }
}
