package com.tcrx.domain.repository;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RegistrationJobRepository extends CrudRepository<RegistrationJob, UUID> {
    
    @Query("SELECT * FROM registration_jobs WHERE user_id = :userId ORDER BY created_at DESC")
    List<RegistrationJob> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);
    
    @Query("SELECT * FROM registration_jobs WHERE status = :status ORDER BY start_at ASC")
    List<RegistrationJob> findByStatusOrderByStartAtAsc(@Param("status") JobStatus status);
    
    @Query("SELECT * FROM registration_jobs WHERE status = :status AND start_at <= :startAt ORDER BY start_at ASC")
    List<RegistrationJob> findByStatusAndStartAtBeforeOrderByStartAtAsc(
        @Param("status") JobStatus status, 
        @Param("startAt") Instant startAt
    );
    
    @Query("SELECT * FROM registration_jobs WHERE idempotency_key = :idempotencyKey")
    Optional<RegistrationJob> findByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);
    
    @Query("SELECT * FROM registration_jobs WHERE status IN ('PENDING', 'READY', 'IN_PROGRESS') ORDER BY start_at ASC")
    List<RegistrationJob> findActiveJobs();
    
    @Query("SELECT * FROM registration_jobs WHERE status = 'SUCCEEDED' AND billed = false")
    List<RegistrationJob> findUnbilledSuccessfulJobs();
}
