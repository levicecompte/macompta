package com.macompta.application.port.in;

import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Exercice;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Port entrant : page d'accueil du dossier, tableau de bord et recherche (module 3.14, ACC-01 à ACC-09). */
public interface AccueilUseCase {

    TableauDeBord tableauDeBord(UUID dossierId, UUID exerciceId);

    /** Recherche des comptes (numéro, libellé) et des écritures (libellé, pièce, montant). */
    ResultatRecherche rechercher(UUID dossierId, String texte);

    enum Niveau { ALERTE, ATTENTION, INFORMATION }

    /** Point d'attention ; {@code page} désigne la page de l'application où le traiter. */
    record Alerte(Niveau niveau, String message, String page) {
    }

    record Mois(String mois, BigDecimal produits, BigDecimal charges, BigDecimal tresorerie) {
    }

    record TableauDeBord(UUID dossierId, String societe, boolean demonstration, Exercice exercice,
                         BigDecimal produits, BigDecimal charges, BigDecimal resultat, BigDecimal tresorerie,
                         BigDecimal creancesClients, BigDecimal clientsEnRetard, BigDecimal dettesFournisseurs,
                         BigDecimal tvaCollectee, BigDecimal tvaDeductible,
                         long ecrituresBrouillard, long ecrituresSimulation, long lignesTiersNonLettrees,
                         long lignesBanqueNonPointees, List<Mois> mois, List<Alerte> alertes) {
    }

    record ResultatRecherche(List<Compte> comptes, List<Ecriture> ecritures) {
    }
}
