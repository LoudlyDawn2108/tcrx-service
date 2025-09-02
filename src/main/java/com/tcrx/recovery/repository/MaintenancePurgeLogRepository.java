package com.tcrx.recovery.repository;

import com.tcrx.recovery.model.MaintenancePurgeLog;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MaintenancePurgeLogRepository extends CrudRepository<MaintenancePurgeLog, Integer> {
}
