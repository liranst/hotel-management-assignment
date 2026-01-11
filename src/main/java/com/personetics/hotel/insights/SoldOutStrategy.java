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
 * Strategy to detect sold out situations
 * 
 * Analyzes room availability over the next 7 days and generates insights
 * when any room type has exactly 0 rooms available (completely sold out).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SoldOutStrategy implements InsightStrategy {

    private static final int FORECAST_DAYS = 30;

    private final RoomAvailabilityRepository roomAvailabilityRepository;
    private final HotelRepository hotelRepository;

    @Override
    public List<Insight> generateInsights(String hotelId) {
        log.debug("Running SoldOutStrategy for hotel {}", hotelId);
        
        List<Insight> insights = new ArrayList<>();
        
        // Fetch hotel to get total inventory
        Optional<Hotel> hotelOpt = hotelRepository.findById(hotelId);
        if (hotelOpt.isEmpty()) {
            log.warn("Hotel {} not found, skipping SoldOutStrategy", hotelId);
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
        
        // Check each availability record for sold out situations
        for (RoomAvailability availability : availabilities) {
            // Trigger only when availability is exactly 0
            if (availability.getAvailableRooms() == 0) {
                String roomType = availability.getId().getRoomType();
                LocalDate date = availability.getId().getDate();
                Integer totalRooms = totalInventory.get(roomType);
                
                if (totalRooms == null) {
                    log.warn("Room type {} not found in hotel {} inventory", roomType, hotelId);
                    continue;
                }
                
                Map<String, Object> evidence = new HashMap<>();
                evidence.put("roomType", roomType);
                evidence.put("date", date);
                evidence.put("availableRooms", 0);
                evidence.put("totalRooms", totalRooms);
                evidence.put("status", "SOLD_OUT");
                
                Insight insight = Insight.builder()
                        .type("SOLD_OUT")
                        .severity(Severity.HIGH)
                        .explanation(String.format(
                                "URGENT: Room type '%s' is completely sold out on %s (0/%d rooms available). " +
                                "This represents 100%% occupancy. Consider dynamic pricing adjustments or " +
                                "prepare for potential overbooking requests.",
                                roomType, date, totalRooms))
                        .evidence(evidence)
                        .build();
                
                insights.add(insight);
                log.info("Generated SOLD_OUT insight for hotel {}, room type {} on {}", 
                        hotelId, roomType, date);
            }
        }
        
        return insights;
    }
}
