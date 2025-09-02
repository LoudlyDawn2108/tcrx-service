package com.tcrx.domain.repository;

import com.tcrx.domain.model.MaintenancePurgeLog;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MaintenancePurgeLogRepository extends CrudRepository<MaintenancePurgeLog, Integer> {
}
