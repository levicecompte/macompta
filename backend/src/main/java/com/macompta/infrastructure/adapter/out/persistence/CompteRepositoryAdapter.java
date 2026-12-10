package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.CompteRepository;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.NumeroCompte;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
@Transactional(readOnly = true)
class CompteRepositoryAdapter implements CompteRepository {

    /** Nom de la contrainte d'unicité posée par la migration V1. */
    private static final String CONTRAINTE_NUMERO_UNIQUE = "uk_compte_numero";

    private final CompteJpaRepository jpa;

    CompteRepositoryAdapter(CompteJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Compte enregistrer(Compte compte) {
        try {
            jpa.saveAndFlush(PersistenceMapper.versEntite(compte));
            return compte;
        } catch (DataIntegrityViolationException e) {
            // Deux créations simultanées du même numéro : la base tranche.
            String cause = String.valueOf(e.getMostSpecificCause().getMessage());
            if (cause.contains(CONTRAINTE_NUMERO_UNIQUE)) {
                throw new CompteDejaExistantException(compte.numero());
            }
            throw e;
        }
    }

    @Override
    public boolean existe(NumeroCompte numero) {
        return jpa.existsByNumero(numero.valeur());
    }

    @Override
    public Set<NumeroCompte> existantsParmi(Collection<NumeroCompte> numeros) {
        if (numeros.isEmpty()) {
            return Set.of();
        }
        List<String> valeurs = numeros.stream().map(NumeroCompte::valeur).toList();
        return jpa.findByNumeroIn(valeurs).stream()
                .map(e -> new NumeroCompte(e.getNumero()))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public List<Compte> tousParNumero() {
        return jpa.findAllByOrderByNumeroAsc().stream().map(PersistenceMapper::versDomaine).toList();
    }
}
