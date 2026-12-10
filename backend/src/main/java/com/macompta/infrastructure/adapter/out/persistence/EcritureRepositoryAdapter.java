package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.model.Ecriture;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
@Transactional(readOnly = true)
class EcritureRepositoryAdapter implements EcritureRepository {

    private final EcritureJpaRepository jpa;

    EcritureRepositoryAdapter(EcritureJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Ecriture enregistrer(Ecriture ecriture) {
        jpa.save(PersistenceMapper.versEntite(ecriture));
        return ecriture;
    }

    @Override
    public List<Ecriture> toutesRecentesDabord() {
        return jpa.findAllByOrderByDateEcritureDescCreeLeDesc().stream()
                .map(PersistenceMapper::versDomaine)
                .toList();
    }
}
