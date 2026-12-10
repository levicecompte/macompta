package com.macompta.application.port.in;

import com.macompta.domain.etat.Etat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : éditions comptables (module 3.9, ETA-01 à ETA-15). */
public interface EtatsUseCase {

    Etat produire(UUID dossierId, TypeEtat type, Critere critere);

    /** Lettres de relance des clients en retard de paiement (ETA-09). */
    List<Relance> relances(UUID dossierId, Critere critere, int niveau);

    enum TypeEtat {
        GRAND_LIVRE, BALANCE, JOURNAL, CENTRALISATEUR, BROUILLARD, TVA, ECHEANCIER, BALANCE_AGEE, ENCOURS,
        PENALITES, BILAN, RESULTAT, SIG, STATISTIQUES
    }

    /**
     * Sélection commune des éditions (ETA-02). Période et exercice par défaut : l'exercice en
     * cours. Seules les écritures validées sont éditées (RG-14), sauf demande contraire.
     */
    record Critere(UUID exerciceId, LocalDate du, LocalDate au, String journal, String racine, String compte,
                   boolean brouillard, boolean simulation, boolean comparatif) {

        public static Critere exercice(UUID exerciceId) {
            return new Critere(exerciceId, null, null, null, null, null, false, false, false);
        }
    }

    record FactureEnRetard(String piece, LocalDate date, LocalDate echeance, String libelle, BigDecimal montant,
                           long joursRetard) {
    }

    record Relance(String compte, String client, String adresse, int niveau, String objet, String corps,
                   List<FactureEnRetard> factures, BigDecimal total, String signature, String mentionsLegales) {
    }
}
