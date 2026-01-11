package com.personetics.hotel.insights;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO representing a business insight about hotel operations
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Insight {
    
    /**
     * Type of insight (e.g., "LOW_AVAILABILITY", "SALES_SPIKE")
     */
    private String type;
    
    /**
     * Severity level of the insight
     */
    private Severity severity;
    
    /**
     * Human-readable explanation of the insight
     */
    private String explanation;
    
    /**
     * Supporting evidence or data for the insight
     */
    private Object evidence;
}
