package com.example.localstacker.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class ServerNode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String ipAddress;
    private int sshPort = 22;
    private String username;
    private String password;
    private String status = "UNKNOWN";
}