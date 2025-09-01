package com.tcrx.dispatcher.config;

import com.tcrx.dispatcher.service.DispatcherService;
import com.tcrx.dispatcher.service.JobEventPublisher;
import com.tcrx.dispatcher.service.InMemoryJobEventPublisher;
import com.tcrx.dispatcher.service.UpstreamRegistrationService;
import com.tcrx.dispatcher.service.MockUpstreamRegistrationService;
import com.tcrx.dispatcher.service.BillingService;
import com.tcrx.dispatcher.service.CreditLedgerBillingService;
import com.tcrx.scheduler.service.DispatchChannel;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.credits.service.CreditLedger;
import io.micrometer.core.instrument.MeterRegistry;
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
    public JobEventPublisher jobEventPublisher() {
        return new InMemoryJobEventPublisher();
    }
    
    @Bean
    public BillingService billingService(CreditLedger creditLedger) {
        return new CreditLedgerBillingService(creditLedger);
    }
    
    @Bean
    public UpstreamRegistrationService upstreamRegistrationService() {
        // For now, return a mock implementation
        // TODO: Replace with real implementation in Phase 07
        return new MockUpstreamRegistrationService();
    }
    
    @Bean
    public DispatcherService dispatcherService(
            DispatchChannel dispatchChannel,
            RegistrationJobRepository jobRepository,
            RegistrationJobAttemptRepository attemptRepository,
            UpstreamRegistrationService upstreamService,
            JobEventPublisher eventPublisher,
            BillingService billingService,
            TimeProvider timeProvider,
            DispatcherProperties properties,
            MeterRegistry meterRegistry) {
        return new DispatcherService(
            dispatchChannel,
            jobRepository,
            attemptRepository,
            upstreamService,
            eventPublisher,
            billingService,
            timeProvider,
            properties,
            meterRegistry
        );
    }
}
