package com.tcrx.scheduler.config;

import com.tcrx.scheduler.service.DispatchChannel;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for the scheduler module.
 */
@Configuration
@EnableConfigurationProperties(SchedulerProperties.class)
public class SchedulerConfig {
    
    @Bean
    public DispatchChannel dispatchChannel() {
        return new DispatchChannel();
    }
}
