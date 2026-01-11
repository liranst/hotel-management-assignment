package com.personetics.hotel.insights;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Service for generating hotel insights using multiple strategies
 * 
 * This service implements the Strategy Pattern by maintaining a list of
 * InsightStrategy implementations. Spring automatically injects all beans
 * that implement InsightStrategy into the strategies list.
 * 
 * To add a new insight type:
 * 1. Create a class implementing InsightStrategy
 * 2. Annotate it with @Component
 * 3. Spring will automatically register it with this service
 * 
 * This design provides excellent extensibility without modifying existing code.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InsightService {

    /**
     * List of all insight strategies
     * Spring automatically injects all beans implementing InsightStrategy
     */
    private final List<InsightStrategy> strategies;

    /**
     * Generate insights for a hotel using all registered strategies
     * 
     * @param hotelId the hotel identifier to analyze
     * @return combined list of insights from all strategies
     */
    public List<Insight> getInsights(String hotelId) {
        log.info("Generating insights for hotel {} using {} strategies", 
                hotelId, strategies.size());
        
        List<Insight> allInsights = new ArrayList<>();
        
        for (InsightStrategy strategy : strategies) {
            try {
                log.debug("Executing strategy: {}", strategy.getStrategyName());
                
                List<Insight> insights = strategy.generateInsights(hotelId);
                
                if (insights != null && !insights.isEmpty()) {
                    allInsights.addAll(insights);
                    log.debug("Strategy {} generated {} insights", 
                            strategy.getStrategyName(), insights.size());
                } else {
                    log.debug("Strategy {} generated no insights", strategy.getStrategyName());
                }
                
            } catch (Exception e) {
                // Don't let one strategy failure break the entire insight generation
                log.error("Error executing strategy {}: {}", 
                        strategy.getStrategyName(), e.getMessage(), e);
            }
        }
        
        log.info("Generated total of {} insights for hotel {}", allInsights.size(), hotelId);
        return allInsights;
    }
    
    /**
     * Get list of all registered strategy names
     * Useful for monitoring and debugging
     * 
     * @return list of strategy names
     */
    public List<String> getRegisteredStrategies() {
        return strategies.stream()
                .map(InsightStrategy::getStrategyName)
                .toList();
    }
}
