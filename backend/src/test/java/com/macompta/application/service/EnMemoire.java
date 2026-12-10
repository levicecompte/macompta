package com.macompta.application.service;

import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.NumeroCompte;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Adaptateurs sortants en mémoire : grâce aux ports, les cas d'usage se testent
 * sans Spring ni base de données.
 */
final class EnMemoire {

    private EnMemoire() {
    }

    static final class Comptes implements CompteRepository {

        private final Map<NumeroCompte, Compte> parNumero = new LinkedHashMap<>();

        @Override
        public Compte enregistrer(Compte compte) {
            parNumero.put(compte.numero(), compte);
            return compte;
        }

        @Override
        public boolean existe(NumeroCompte numero) {
            return parNumero.containsKey(numero);
        }

        @Override
        public Set<NumeroCompte> existantsParmi(Collection<NumeroCompte> numeros) {
            return numeros.stream().filter(parNumero::containsKey).collect(Collectors.toSet());
        }

        @Override
        public List<Compte> tousParNumero() {
            return parNumero.values().stream().sorted(Comparator.comparing(c -> c.numero().valeur())).toList();
        }
    }

    static final class Ecritures implements EcritureRepository {

        final List<Ecriture> enregistrees = new ArrayList<>();

        @Override
        public Ecriture enregistrer(Ecriture ecriture) {
            enregistrees.add(ecriture);
            return ecriture;
        }

        @Override
        public List<Ecriture> toutesRecentesDabord() {
            return enregistrees.reversed();
        }
    }
}
