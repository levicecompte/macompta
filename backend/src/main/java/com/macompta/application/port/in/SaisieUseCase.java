package com.macompta.application.port.in;

import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : saisie, contrôle, validation et correction des écritures (modules 3.3 et 3.4). */
public interface SaisieUseCase {

    List<Ecriture> rechercher(UUID dossierId, Filtre filtre);

    Ecriture consulter(UUID dossierId, UUID ecritureId);

    /**
     * Contrôle (ECR-02) puis enregistre l'écriture au statut choisi (SAI-14). Une écriture non
     * soldée en brouillard peut porter l'écart au compte d'attente (SAI-13, RG-02).
     */
    Ecriture saisir(UUID dossierId, Saisie saisie);

    /** Modifie une écriture en brouillard ou en simulation (ECR-01, RG-04). */
    Ecriture modifier(UUID dossierId, UUID ecritureId, Saisie saisie);

    void supprimer(UUID dossierId, UUID ecritureId);

    /** Nombre d'écritures que la validation concernerait (ECR-03). */
    long compterAValider(UUID dossierId, Validation validation);

    /** Valide le brouillard et attribue les numéros de mouvement (ECR-03, RG-05). */
    int valider(UUID dossierId, Validation validation);

    Ecriture contrepasser(UUID dossierId, UUID ecritureId, Contrepassation contrepassation);

    /** Corrige une ligne validée en la transférant sur un autre compte (ECR-05). */
    Ecriture reimputer(UUID dossierId, Reimputation reimputation);

    record Filtre(LocalDate du, LocalDate au, String journal, StatutEcriture statut, String compte, String texte, int limite) {
    }

    record Saisie(String journal, LocalDate date, String piece, String libelle, StatutEcriture statut,
                  List<Ligne> lignes, boolean solderSurAttente, boolean ignorerDoublon) {
    }

    record Ligne(String compte, String libelle, BigDecimal debit, BigDecimal credit, LocalDate echeance,
                 String modePaiement, String reference, String analytique, BigDecimal quantite) {

        public static Ligne debit(String compte, BigDecimal montant) {
            return new Ligne(compte, null, montant, null, null, null, null, null, null);
        }

        public static Ligne credit(String compte, BigDecimal montant) {
            return new Ligne(compte, null, null, montant, null, null, null, null, null);
        }
    }

    record Validation(LocalDate du, LocalDate au, String journal, boolean inclureSimulations, List<UUID> ecritures) {
    }

    record Contrepassation(LocalDate date, String journal, String libelle, StatutEcriture statut) {
    }

    record Reimputation(UUID ligne, String nouveauCompte, LocalDate date, String journal, StatutEcriture statut) {
    }
}
