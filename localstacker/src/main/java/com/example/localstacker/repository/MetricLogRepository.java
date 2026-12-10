package com.example.localstacker.repository;

import com.example.localstacker.model.MetricLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MetricLogRepository extends JpaRepository<MetricLog, Long> {
    List<MetricLog> findByServerId(Long serverId);
}