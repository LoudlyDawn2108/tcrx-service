package com.tcrx.credits.repository;

import com.tcrx.credits.model.CreditLedgerEntry;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CreditLedgerRepository extends CrudRepository<CreditLedgerEntry, Long> {
    
    @Query("SELECT * FROM user_credits_ledger WHERE user_id = :userId ORDER BY created_at DESC")
    List<CreditLedgerEntry> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);
    
    @Query("SELECT COALESCE(SUM(delta), 0) FROM user_credits_ledger WHERE user_id = :userId")
    int calculateCurrentBalance(@Param("userId") UUID userId);
    
    @Query("SELECT * FROM user_credits_ledger WHERE job_id = :jobId")
    List<CreditLedgerEntry> findByJobId(@Param("jobId") UUID jobId);
}
