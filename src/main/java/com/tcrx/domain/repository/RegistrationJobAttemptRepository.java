package com.tcrx.domain.repository;

import com.tcrx.domain.model.RegistrationJobAttempt;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RegistrationJobAttemptRepository extends CrudRepository<RegistrationJobAttempt, Long> {
    
    @Query("SELECT * FROM registration_job_attempts WHERE job_id = :jobId ORDER BY attempt_number DESC")
    List<RegistrationJobAttempt> findByJobIdOrderByAttemptNumberDesc(@Param("jobId") UUID jobId);
    
    @Query("SELECT * FROM registration_job_attempts WHERE job_id = :jobId AND started_at >= :since ORDER BY attempt_number DESC")
    List<RegistrationJobAttempt> findByJobIdAndStartedAtAfterOrderByAttemptNumberDesc(
        @Param("jobId") UUID jobId, 
        @Param("since") Instant since
    );
    
    @Query("SELECT * FROM registration_job_attempts WHERE job_id = :jobId ORDER BY attempt_number DESC LIMIT 1")
    Optional<RegistrationJobAttempt> findLatestByJobId(@Param("jobId") UUID jobId);
    
    @Query("SELECT COUNT(*) FROM registration_job_attempts WHERE job_id = :jobId")
    int countByJobId(@Param("jobId") UUID jobId);
    
    @Query("SELECT COUNT(*) FROM registration_job_attempts WHERE started_at < :cutoff")
    long countByStartedAtBefore(@Param("cutoff") Instant cutoff);
    
    @Modifying
    @Query("DELETE FROM registration_job_attempts WHERE started_at < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
