package com.tcrx.credits.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for pricing and credit settings
 */
@Configuration
@ConfigurationProperties(prefix = "pricing")
public class PricingProperties {
    
    private long pricePerSuccess = 1;
    private int initialFreeCredits = 10;
    
    public long pricePerSuccess() {
        return pricePerSuccess;
    }
    
    public void setPricePerSuccess(long pricePerSuccess) {
        this.pricePerSuccess = pricePerSuccess;
    }
    
    public int initialFreeCredits() {
        return initialFreeCredits;
    }
    
    public void setInitialFreeCredits(int initialFreeCredits) {
        this.initialFreeCredits = initialFreeCredits;
    }
}
