package com.macompta.application.port.in;

import com.macompta.domain.model.CodeAnalytique;
import com.macompta.domain.model.LigneComptable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : comptabilité analytique et budgets (ANA-01 à ANA-06). */
public interface AnalytiqueUseCase {

    List<CodeAnalytique> codes(UUID dossierId);

    /** Crée le code ou modifie celui de même code (ANA-01). */
    CodeAnalytique enregistrer(UUID dossierId, CodeAnalytique code);

    /** Refusé si le code est utilisé par une ligne ou proposé par défaut sur un compte. */
    void supprimer(UUID dossierId, String code);

    /** Budget d'un code budgétaire pour un exercice ; un montant nul le retire (ANA-04). */
    void definirBudget(UUID dossierId, UUID exerciceId, String code, BigDecimal montant);

    /** Budget comparé au réalisé de l'exercice, code par code (ANA-04). */
    SuiviBudgetaire suivi(UUID dossierId, UUID exerciceId, boolean inclureBrouillard);

    /** Lignes ventilées sur un code, sur une période (ANA-03). */
    List<LigneComptable> consultation(UUID dossierId, String code, LocalDate du, LocalDate au, boolean inclureBrouillard);

    /** Balance analytique : par code, les comptes de gestion mouvementés (ANA-06). */
    BalanceAnalytique balance(UUID dossierId, LocalDate du, LocalDate au, boolean inclureBrouillard);

    record LigneSuivi(String code, String libelle, BigDecimal budget, BigDecimal realise, BigDecimal ecart,
                      BigDecimal pourcentage) {
    }

    record SuiviBudgetaire(UUID exerciceId, String exercice, List<LigneSuivi> lignes, BigDecimal totalBudget,
                           BigDecimal totalRealise) {
    }

    record CompteVentile(String compte, String libelle, BigDecimal debit, BigDecimal credit, BigDecimal solde) {
    }

    /** Section d'un code ; le code nul regroupe les lignes de gestion non ventilées. */
    record Section(String code, String libelle, List<CompteVentile> comptes, BigDecimal charges, BigDecimal produits,
                   BigDecimal resultat) {
    }

    record BalanceAnalytique(LocalDate du, LocalDate au, List<Section> sections) {
    }
}
