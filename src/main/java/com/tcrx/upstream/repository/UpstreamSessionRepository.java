package com.tcrx.upstream.repository;

import com.tcrx.upstream.model.UpstreamSession;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing upstream sessions.
 */
@Repository
public interface UpstreamSessionRepository extends CrudRepository<UpstreamSession, Long> {
    
    /**
     * Find the most recent valid session for a user.
     */
    @Query("SELECT * FROM upstream_sessions WHERE user_id = :userId AND expires_at > :now ORDER BY created_at DESC LIMIT 1")
    Optional<UpstreamSession> findValidSessionByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
    
    @Query("SELECT * FROM upstream_sessions WHERE user_id = :userId ORDER BY created_at DESC")
    List<UpstreamSession> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);
    
    /**
     * Delete expired sessions.
     */
    @Modifying
    @Query("DELETE FROM upstream_sessions WHERE expires_at <= :now")
    int deleteExpiredSessions(@Param("now") Instant now);
    
    /**
     * Delete all sessions for a user.
     */
    @Modifying
    @Query("DELETE FROM upstream_sessions WHERE user_id = :userId")
    int deleteByUserId(@Param("userId") UUID userId);
}
