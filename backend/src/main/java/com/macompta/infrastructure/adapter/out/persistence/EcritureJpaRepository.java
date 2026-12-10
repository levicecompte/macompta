package com.macompta.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface EcritureJpaRepository extends JpaRepository<EcritureJpaEntity, UUID> {

    @EntityGraph(attributePaths = "lignes")
    List<EcritureJpaEntity> findAllByOrderByDateEcritureDescCreeLeDesc();
}
