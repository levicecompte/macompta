package com.macompta.application.port.out;

import com.macompta.domain.model.Compte;
import com.macompta.domain.model.NumeroCompte;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Port sortant : stockage du plan comptable. */
public interface CompteRepository {

    /**
     * Enregistre un nouveau compte.
     *
     * @throws com.macompta.domain.exception.CompteDejaExistantException si le numéro est déjà pris
     */
    Compte enregistrer(Compte compte);

    boolean existe(NumeroCompte numero);

    /** Parmi les numéros demandés, ceux qui existent dans le plan comptable. */
    Set<NumeroCompte> existantsParmi(Collection<NumeroCompte> numeros);

    List<Compte> tousParNumero();
}
