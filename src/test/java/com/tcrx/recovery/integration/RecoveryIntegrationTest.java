package com.tcrx.recovery.integration;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import com.tcrx.domain.model.RegistrationJobAttempt;
import com.tcrx.domain.model.User;
import com.tcrx.domain.repository.RegistrationJobAttemptRepository;
import com.tcrx.domain.repository.RegistrationJobRepository;
import com.tcrx.domain.repository.UserRepository;
import com.tcrx.infrastructure.time.TimeProvider;
import com.tcrx.recovery.service.RecoveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Time;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@SpringJUnitConfig
@ActiveProfiles("test")
@Testcontainers
@Transactional
class RecoveryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("tcrx_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private RecoveryService recoveryService;

    @Autowired
    private RegistrationJobRepository jobRepository;

    @Autowired
    private JdbcAggregateTemplate jdbcAggregateTemplate;

    @Autowired
    private RegistrationJobAttemptRepository attemptRepository;

    @Autowired
    private TimeProvider timeProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID userId;

    @BeforeEach
    void setUp() {
        // Create unique user for each test to avoid conflicts
        String uniqueUsername = "testuser_" + System.currentTimeMillis() + "_" + Math.random();
        User user = User.create(uniqueUsername, "passwordhash").withCredits(0);
        User savedUser = userRepository.save(user);
        userId = savedUser.getId();
    }


    @Test
    void endToEndRecoveryScenario() {
        // Phase 1: Create a job and move to IN_PROGRESS
        Instant now = timeProvider.now();
        
        RegistrationJob job = RegistrationJob.create(
            userId,
            "CS101",
            "2025-1",
            now.plusSeconds(3600),
            "recovery-test-key-" + System.currentTimeMillis(),
            100,
            30000L
        );
        
        job = jobRepository.save(job);
        
        // Move to IN_PROGRESS
        jobRepository.transition(job.id(), JobStatus.PENDING, JobStatus.READY, now);
        jobRepository.transition(job.id(), JobStatus.READY, JobStatus.IN_PROGRESS, now);
        
        // Phase 2: Artificially make last_attempt_at old by updating directly
        Instant staleTime = now.minusSeconds(120).truncatedTo(ChronoUnit.MICROS); // 2 minutes ago
        // Re-fetch the job from the database to get its current state
        RegistrationJob currentJob = jobRepository.findById(job.id()).orElseThrow();

        // Now create the updated version from the *fresh* object
        RegistrationJob updatedJob = currentJob.withLastAttemptAt(staleTime);
        jobRepository.save(updatedJob);
        
        // Verify job is IN_PROGRESS and stale
        RegistrationJob savedJob = jobRepository.findById(job.id()).orElseThrow();
        assertThat(savedJob.status()).isEqualTo(JobStatus.IN_PROGRESS);
        assertThat(savedJob.lastAttemptAt()).isEqualTo(staleTime);
        
        // Phase 3: Simulate application restart - perform recovery
        recoveryService.performStartupRecovery();
        
        // Phase 4: Verify job is back to READY
        RegistrationJob recoveredJob = jobRepository.findById(job.id()).orElseThrow();
        assertThat(recoveredJob.status()).isEqualTo(JobStatus.READY);
    }
    
    @Test
    void attemptPurgeAfterRetention() {
        // Phase 1: Create job with old attempts
        Instant now = timeProvider.now();

        RegistrationJob job = RegistrationJob.create(
                userId,
                "CS102",
                "2025-1",
                now.plusSeconds(3600),
                "purge-test-key-" + System.currentTimeMillis(),
                100,
                30000L
        );

        job = jobRepository.save(job);

        // Create attempts using direct SQL to control timestamps
        Instant oldTime = now.minus(Duration.ofDays(8)); // 8 days ago, beyond 7-day retention

        // Insert old attempts directly with SQL
        String sql = """
            INSERT INTO registration_job_attempts
            (job_id, attempt_number, started_at, status)
            VALUES (?, ?, ?, ?)
        """;

        jdbcTemplate.update(sql, job.id(), 1, Timestamp.from(oldTime), "IN_PROGRESS");

        jdbcTemplate.update(sql, job.id(), 2, Timestamp.from(oldTime.plusSeconds(30)), "IN_PROGRESS");

        // Create recent attempt normally
        RegistrationJobAttempt recentAttempt = RegistrationJobAttempt.start(job.id(), 3);
        attemptRepository.save(recentAttempt);

        // Verify all attempts exist
        List<RegistrationJobAttempt> allAttempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(job.id());
        assertThat(allAttempts).hasSize(3);

        // Phase 2: Run purge
        recoveryService.purgeOldAttempts();

        // Phase 3: Verify old attempts are purged, recent one remains
        List<RegistrationJobAttempt> remainingAttempts = attemptRepository.findByJobIdOrderByAttemptNumberDesc(job.id());
        assertThat(remainingAttempts).hasSize(1);
        assertThat(remainingAttempts.getFirst().attemptNumber()).isEqualTo(3);
    }
    
    @Test
    void staleJobDetection_VariousScenarios() {
        Instant now = timeProvider.now();
        
        // Scenario 1: Job with stale last_attempt_at
        RegistrationJob staleJob1 = createJobInProgress(userId, "stale1-" + System.currentTimeMillis(), now.minusSeconds(120));
        jdbcAggregateTemplate.insert(staleJob1);
        
        // Scenario 2: Job with null last_attempt_at but old updated_at
        RegistrationJob staleJob2 = new RegistrationJob(
            UUID.randomUUID(), userId, "CS103", "2025-1", now.plusSeconds(3600),
            JobStatus.IN_PROGRESS, "stale2-" + System.currentTimeMillis(), 100, 30000L,
            now.minusSeconds(3600), now.minusSeconds(120), null, null, false
        );
        jdbcAggregateTemplate.insert(staleJob2);
        
        // Scenario 3: Recent job that should not be stale
        RegistrationJob recentJob = createJobInProgress(userId, "recent-" + System.currentTimeMillis(), now.minusSeconds(30));
        jdbcAggregateTemplate.insert(recentJob);
        
        // Get stale jobs
        List<RegistrationJob> staleJobs = recoveryService.getStaleJobs();
        
        // Verify only stale jobs are returned
        assertThat(staleJobs).hasSize(2);
        assertThat(staleJobs.stream().allMatch(j -> j.idempotencyKey().startsWith("stale")))
            .isTrue();
    }
    
    private RegistrationJob createJobInProgress(UUID userId, String idempotencyKey, Instant lastAttemptAt) {
        Instant now = timeProvider.now();
        return new RegistrationJob(
            UUID.randomUUID(),
            userId,
            "CS101",
            "2025-1",
            now.plusSeconds(3600),
            JobStatus.IN_PROGRESS,
            idempotencyKey,
            100,
            30000L,
            now.minusSeconds(3600),
            now.minusSeconds(60),
            null,
            lastAttemptAt,
            false
        );
    }
}
