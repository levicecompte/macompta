package com.macompta.application.port.in;

import com.macompta.domain.model.PrevisionTresorerie;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : trésorerie prévisionnelle (TRE-01 à TRE-03). */
public interface TresorerieUseCase {

    /**
     * Plan mois par mois : solde des comptes de trésorerie au début, échéances clients,
     * fournisseurs et emprunts non réglées, prévisions saisies (TRE-01, TRE-02). Les échéances
     * déjà dépassées sont reportées sur le premier mois.
     */
    PlanTresorerie plan(UUID dossierId, LocalDate debut, int nombreMois, boolean inclureBrouillard);

    List<PrevisionTresorerie> previsions(UUID dossierId);

    PrevisionTresorerie enregistrerPrevision(UUID dossierId, PrevisionTresorerie prevision);

    void supprimerPrevision(UUID dossierId, UUID previsionId);

    /** Efface toutes les prévisions saisies (TRE-03). */
    void reinitialiser(UUID dossierId);

    enum Origine { CLIENTS, FOURNISSEURS, EMPRUNTS, PREVISIONS }

    record Flux(Origine origine, String compte, String libelle, LocalDate date, BigDecimal montant, boolean enRetard) {
    }

    record Mois(LocalDate mois, BigDecimal soldeInitial, BigDecimal clients, BigDecimal fournisseurs, BigDecimal emprunts,
                BigDecimal previsions, BigDecimal soldeFinal, List<Flux> flux) {
    }

    record SoldeTresorerie(String compte, String libelle, BigDecimal solde) {
    }

    record PlanTresorerie(LocalDate debut, BigDecimal soldeInitial, List<SoldeTresorerie> comptes, List<Mois> mois) {
    }
}
