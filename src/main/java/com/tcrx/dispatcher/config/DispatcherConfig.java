package com.tcrx.dispatcher.config;

import com.tcrx.dispatcher.service.BillingService;
import com.tcrx.dispatcher.service.CreditLedgerBillingService;
import com.tcrx.credits.service.CreditLedger;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for the dispatcher module.
 */
@Configuration
@EnableConfigurationProperties(DispatcherProperties.class)
public class DispatcherConfig {
    
    @Bean
    public BillingService billingService(CreditLedger creditLedger) {
        return new CreditLedgerBillingService(creditLedger);
    }
}
