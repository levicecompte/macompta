package com.macompta.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/** Cumul des mouvements d'un compte. Solde positif = débiteur, négatif = créditeur. */
public record LigneBalance(NumeroCompte compte, String libelle, BigDecimal totalDebit, BigDecimal totalCredit) {

    public LigneBalance {
        Objects.requireNonNull(compte, "compte");
        Objects.requireNonNull(totalDebit, "totalDebit");
        Objects.requireNonNull(totalCredit, "totalCredit");
    }

    public BigDecimal solde() {
        return totalDebit.subtract(totalCredit);
    }
}
