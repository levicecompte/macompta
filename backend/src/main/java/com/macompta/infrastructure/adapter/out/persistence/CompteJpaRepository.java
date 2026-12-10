package com.macompta.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface CompteJpaRepository extends JpaRepository<CompteJpaEntity, UUID> {

    boolean existsByNumero(String numero);

    List<CompteJpaEntity> findByNumeroIn(Collection<String> numeros);

    List<CompteJpaEntity> findAllByOrderByNumeroAsc();
}
