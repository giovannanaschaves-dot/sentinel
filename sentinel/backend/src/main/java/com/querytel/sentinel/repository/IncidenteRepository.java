package com.querytel.sentinel.repository;

import com.querytel.sentinel.model.Incidente;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IncidenteRepository extends JpaRepository<Incidente, Long> {

    @Override
    @EntityGraph(attributePaths = "analista")
    List<Incidente> findAll(Sort sort);

    @Override
    @EntityGraph(attributePaths = "analista")
    Optional<Incidente> findById(Long id);

    boolean existsByAnalistaId(Long analistaId);
}