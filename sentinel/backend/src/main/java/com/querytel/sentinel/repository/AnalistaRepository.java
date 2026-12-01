package com.querytel.sentinel.repository;

import com.querytel.sentinel.model.Analista;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalistaRepository extends JpaRepository<Analista, Long> {

    boolean existsByEmailIgnoreCase(String email);
}