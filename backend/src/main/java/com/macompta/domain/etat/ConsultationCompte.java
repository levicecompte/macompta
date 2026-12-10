package com.macompta.domain.etat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Consultation d'un compte (CPT-08) : cumuls mensuels de l'exercice distinguant validé, brouillard
 * et simulation, soldes validés des exercices N à N-10, et pour un compte pointable les soldes
 * réel, pointé et non pointé (CPT-07).
 */
public record ConsultationCompte(
        String compte,
        String libelle,
        List<CumulMensuel> cumulsMensuels,
        List<SoldeExercice> soldesExercices,
        SoldesBancaires soldesBancaires) {

    public record CumulMensuel(String mois, BigDecimal debit, BigDecimal credit,
                               BigDecimal soldeValide, BigDecimal soldeBrouillard, BigDecimal soldeSimulation) {
    }

    public record SoldeExercice(String exercice, LocalDate debut, LocalDate fin, boolean cloture,
                                BigDecimal totalDebit, BigDecimal totalCredit, BigDecimal solde) {
    }

    public record SoldesBancaires(BigDecimal reel, BigDecimal pointe, BigDecimal nonPointe,
                                  BigDecimal decouvertAutorise, boolean decouvertDepasse) {
    }
}
