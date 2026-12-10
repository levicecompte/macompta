package com.macompta.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/** Balance générale : une ligne par compte mouvementé, triée par numéro. */
public record Balance(List<LigneBalance> lignes) {

    public Balance {
        lignes = List.copyOf(lignes);
    }

    public BigDecimal totalDebit() {
        return somme(LigneBalance::totalDebit);
    }

    public BigDecimal totalCredit() {
        return somme(LigneBalance::totalCredit);
    }

    /** Toujours vrai si chaque écriture respecte la partie double. */
    public boolean estEquilibree() {
        return totalDebit().compareTo(totalCredit()) == 0;
    }

    private BigDecimal somme(Function<LigneBalance, BigDecimal> montant) {
        return lignes.stream().map(montant).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
