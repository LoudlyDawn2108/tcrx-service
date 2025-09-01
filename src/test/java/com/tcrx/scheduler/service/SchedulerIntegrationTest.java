package com.tcrx.scheduler.service;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.UserRepository;
import com.tcrx.scheduler.service.DispatchChannel;
import com.tcrx.scheduler.service.SchedulerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Transactional
class SchedulerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("tcrx_test")
            .withUsername("test_user")
            .withPassword("test_password");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private RegistrationJobRepository jobRepository;
    
    @Autowired
    private DispatchChannel dispatchChannel;

    @Autowired
    private UserRepository userRepository;

    private UUID userId;

    @Autowired
    private SchedulerService schedulerService;

    @BeforeEach
    void setUp() {
        // Create unique user for each test to avoid conflicts
        String uniqueUsername = "testuser_" + System.currentTimeMillis() + "_" + Math.random();
        User user = User.create(uniqueUsername, "passwordhash").withCredits(0);
        User savedUser = userRepository.save(user);
        userId = savedUser.getId();
    }


    @Test
    void shouldCreateJobAndAddToHeap() {
        // Create a PENDING job
        RegistrationJob job = RegistrationJob.create(
            userId,
            "COURSE123",
            "PERIOD456",
            Instant.now().plusSeconds(300), // 5 minutes in future
            "test-key-" + UUID.randomUUID(),
            5,
            30000L
        );
        
        RegistrationJob savedJob = jobRepository.save(job);
        
        // Verify job was saved as PENDING
        assertThat(savedJob.status()).isEqualTo(JobStatus.PENDING);
        
        // Manually add to heap to test functionality
        schedulerService.addJobToHeap(savedJob.id(), savedJob.startAt());
        
        // Verify heap size
        assertThat(schedulerService.getHeapSize()).isEqualTo(1);
    }
    
    @Test
    void shouldManageDispatchChannel() {
        UUID jobId = UUID.randomUUID();
        
        // Initially empty
        assertThat(schedulerService.getDispatchChannelSize()).isEqualTo(0);
        
        // Add job to channel
        dispatchChannel.dispatch(jobId);
        
        // Should have one job
        assertThat(schedulerService.getDispatchChannelSize()).isEqualTo(1);
        
        // Poll job from channel
        UUID retrievedJobId = dispatchChannel.poll();
        assertThat(retrievedJobId).isEqualTo(jobId);
        
        // Should be empty again
        assertThat(schedulerService.getDispatchChannelSize()).isEqualTo(0);
    }
}
