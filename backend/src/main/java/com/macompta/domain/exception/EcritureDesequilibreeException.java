package com.macompta.domain.exception;

import java.math.BigDecimal;

/** Principe de la partie double : le total des débits doit égaler le total des crédits. */
public class EcritureDesequilibreeException extends RegleMetierException {

    public EcritureDesequilibreeException(BigDecimal totalDebit, BigDecimal totalCredit) {
        super("Écriture déséquilibrée : total débit " + totalDebit.toPlainString()
                + " ≠ total crédit " + totalCredit.toPlainString());
    }
}
