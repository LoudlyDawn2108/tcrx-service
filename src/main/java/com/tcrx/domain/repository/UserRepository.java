package com.tcrx.domain.repository;

import com.tcrx.domain.model.User;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends CrudRepository<User, UUID> {
    
    Optional<User> findByUsername(String username);
    
    boolean existsByUsername(String username);
    
    @Query("SELECT * FROM users WHERE id = :id FOR UPDATE")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);
    
    @Modifying
    @Query("UPDATE users SET credits_cached = :credits WHERE id = :id")
    void updateCredits(@Param("id") UUID id, @Param("credits") int credits);
}
