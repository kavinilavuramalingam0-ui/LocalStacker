package com.example.localstacker.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
public class MetricLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long serverId;
    private String cpuUsage;
    private String memoryUsage;
    private LocalDateTime recordedAt = LocalDateTime.now();
}