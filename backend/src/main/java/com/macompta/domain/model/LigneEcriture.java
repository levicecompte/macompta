package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Mouvement sur un compte : soit un débit, soit un crédit (jamais les deux),
 * strictement positif, avec au plus deux décimales.
 */
public record LigneEcriture(NumeroCompte compte, BigDecimal debit, BigDecimal credit) {

    static final BigDecimal MONTANT_MAX = new BigDecimal("9999999999999.99");

    public LigneEcriture {
        Objects.requireNonNull(compte, "compte");
        debit = normaliser(debit, compte);
        credit = normaliser(credit, compte);
        boolean auDebit = debit.signum() > 0;
        boolean auCredit = credit.signum() > 0;
        if (auDebit == auCredit) {
            throw new RegleMetierException(
                    "Ligne sur le compte " + compte + " : renseigner soit un débit, soit un crédit (strictement positif)");
        }
    }

    public static LigneEcriture debit(NumeroCompte compte, BigDecimal montant) {
        return new LigneEcriture(compte, montant, BigDecimal.ZERO);
    }

    public static LigneEcriture credit(NumeroCompte compte, BigDecimal montant) {
        return new LigneEcriture(compte, BigDecimal.ZERO, montant);
    }

    private static BigDecimal normaliser(BigDecimal montant, NumeroCompte compte) {
        if (montant == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (montant.signum() < 0) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : montant négatif interdit");
        }
        if (montant.compareTo(MONTANT_MAX) > 0) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : montant trop élevé");
        }
        try {
            return montant.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : deux décimales au maximum");
        }
    }
}
