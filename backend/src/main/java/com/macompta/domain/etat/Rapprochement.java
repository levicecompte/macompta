package com.macompta.domain.etat;

import com.macompta.domain.model.LigneComptable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * État de rapprochement bancaire (BQ-02) : le solde comptable à la date du relevé, corrigé des
 * écritures non encore passées en banque, doit égaler le solde du relevé ; l'écart restant
 * correspond aux opérations du relevé absentes de la comptabilité.
 */
public record Rapprochement(
        String compte,
        LocalDate dateReleve,
        BigDecimal soldeReleve,
        BigDecimal soldeComptable,
        List<LigneComptable> nonPointees,
        BigDecimal totalNonPointeDebit,
        BigDecimal totalNonPointeCredit,
        BigDecimal soldeReleveTheorique,
        BigDecimal ecart) {

    public boolean rapproche() {
        return ecart.signum() == 0;
    }
}
