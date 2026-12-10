package com.example.localstacker.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
public class DeploymentRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long serverId;
    private String appName;
    private String imageOrCommand;
    private String status;

    @Column(columnDefinition = "TEXT")
    private String logs;

    private LocalDateTime deployedAt = LocalDateTime.now();
}