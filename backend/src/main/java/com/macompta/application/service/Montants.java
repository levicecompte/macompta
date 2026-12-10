package com.macompta.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.function.Function;

/** Arithmétique monétaire au centime. */
final class Montants {

    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    static final BigDecimal CENT = new BigDecimal("100");

    private Montants() {
    }

    static <T> BigDecimal somme(Collection<T> elements, Function<T, BigDecimal> montant) {
        return elements.stream().map(montant).reduce(ZERO, BigDecimal::add);
    }

    static BigDecimal arrondi(BigDecimal montant) {
        return montant.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal positif(BigDecimal montant) {
        return montant.signum() > 0 ? montant : ZERO;
    }

    static BigDecimal ouZero(BigDecimal montant) {
        return montant == null ? ZERO : montant;
    }

    /** Montant × taux %, arrondi au centime. */
    static BigDecimal pourcentage(BigDecimal montant, BigDecimal taux) {
        return arrondi(montant.multiply(taux).divide(CENT, 6, RoundingMode.HALF_UP));
    }
}
