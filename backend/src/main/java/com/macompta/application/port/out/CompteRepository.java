package com.macompta.application.port.out;

import com.macompta.domain.model.Compte;
import com.macompta.domain.model.NumeroCompte;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port sortant : plan comptable d'un dossier. */
public interface CompteRepository {

    /**
     * Enregistre un nouveau compte.
     *
     * @throws com.macompta.domain.exception.CompteDejaExistantException si le numéro est déjà pris
     */
    Compte enregistrer(UUID dossierId, Compte compte);

    /** Ajoute les comptes absents du plan, ignore ceux qui existent déjà. */
    void enregistrerAbsents(UUID dossierId, Collection<Compte> comptes);

    void modifier(UUID dossierId, Compte compte);

    void supprimer(UUID dossierId, NumeroCompte numero);

    boolean existe(UUID dossierId, NumeroCompte numero);

    Optional<Compte> parNumero(UUID dossierId, NumeroCompte numero);

    /** Parmi les numéros demandés, ceux qui existent dans le plan comptable. */
    Set<NumeroCompte> existantsParmi(UUID dossierId, Collection<NumeroCompte> numeros);

    List<Compte> tousParNumero(UUID dossierId);

    boolean estMouvemente(UUID dossierId, NumeroCompte numero);

    /** Réserve le prochain code de lettrage du compte (AA, AB...). */
    String prochainCodeLettrage(UUID dossierId, NumeroCompte numero);
}
