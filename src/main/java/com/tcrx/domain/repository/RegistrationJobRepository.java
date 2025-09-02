package com.tcrx.domain.repository;

import com.tcrx.domain.model.JobStatus;
import com.tcrx.domain.model.RegistrationJob;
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
public interface RegistrationJobRepository extends CrudRepository<RegistrationJob, UUID> {
    
    @Query("SELECT * FROM registration_jobs WHERE user_id = :userId ORDER BY created_at DESC LIMIT :limit")
    List<RegistrationJob> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId, @Param("limit") int limit);
    
    @Query("SELECT * FROM registration_jobs WHERE user_id = :userId AND status = :status ORDER BY created_at DESC LIMIT :limit")
    List<RegistrationJob> findByUserIdAndStatusOrderByCreatedAtDesc(
        @Param("userId") UUID userId, 
        @Param("status") JobStatus status, 
        @Param("limit") int limit
    );
    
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
    
    @Query("SELECT * FROM registration_jobs WHERE status = 'PENDING' AND start_at <= :cutoff ORDER BY start_at ASC LIMIT 500 FOR UPDATE SKIP LOCKED")
    List<RegistrationJob> selectPendingWithinHorizon(@Param("cutoff") Instant cutoff);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = 'READY', updated_at = :now WHERE id = :id")
    int markReady(@Param("id") UUID id, @Param("now") Instant now);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = :toStatus, updated_at = :now WHERE id = :id AND status = :fromStatus")
    int transition(@Param("id") UUID id, @Param("fromStatus") JobStatus fromStatus, @Param("toStatus") JobStatus toStatus, @Param("now") Instant now);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = 'SUCCEEDED', success_at = :now, updated_at = :now WHERE id = :id AND status != 'SUCCEEDED' AND status != 'SUCCEEDED_UNPAID'")
    int markSucceededIfNot(@Param("id") UUID id, @Param("now") Instant now);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = 'FAILED', updated_at = :now WHERE id = :id")
    int markFailed(@Param("id") UUID id, @Param("now") Instant now);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = 'FAILED', updated_at = :now WHERE id = :id")
    int markFailedWithReason(@Param("id") UUID id, @Param("now") Instant now);
    
    @Modifying
    @Query("UPDATE registration_jobs SET billed = true, updated_at = :now WHERE id = :id")
    int markBilled(@Param("id") UUID id, @Param("now") Instant now);
    
    @Query("SELECT * FROM registration_jobs WHERE status = 'IN_PROGRESS' AND (last_attempt_at < :staleThreshold OR (last_attempt_at IS NULL AND updated_at < :staleThreshold))")
    List<RegistrationJob> findStaleInProgressJobs(@Param("staleThreshold") Instant staleThreshold);
    
    @Modifying
    @Query("UPDATE registration_jobs SET status = 'READY', updated_at = :now WHERE id IN (:ids)")
    int markJobsReady(@Param("ids") List<UUID> ids, @Param("now") Instant now);
}
