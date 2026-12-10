package com.example.localstacker.repository;

import com.example.localstacker.model.DeploymentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DeploymentRecordRepository extends JpaRepository<DeploymentRecord, Long> {
    List<DeploymentRecord> findByServerId(Long serverId);
}