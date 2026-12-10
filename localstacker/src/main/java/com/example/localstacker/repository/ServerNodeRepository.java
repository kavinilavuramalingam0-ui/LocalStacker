package com.example.localstacker.repository;

import com.example.localstacker.model.ServerNode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServerNodeRepository extends JpaRepository<ServerNode, Long> {
}