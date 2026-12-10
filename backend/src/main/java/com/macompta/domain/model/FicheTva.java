package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Type et taux d'un compte de TVA, racine 445 (CPT-06). */
public record FicheTva(TypeTva type, BigDecimal taux) {

    public FicheTva {
        if (type == null) {
            type = TypeTva.AUTRE;
        }
        if (taux != null) {
            if (taux.signum() < 0 || taux.compareTo(new BigDecimal("100")) > 0) {
                throw new RegleMetierException("Taux de TVA : entre 0 et 100 %");
            }
            taux = taux.setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Type proposé d'après la racine du compte (44566 déductible, 44571 collectée...). */
    public static FicheTva parDefaut(NumeroCompte numero) {
        String v = numero.valeur();
        TypeTva type;
        if (v.startsWith("44562")) {
            type = TypeTva.DEDUCTIBLE_IMMOBILISATIONS;
        } else if (v.startsWith("4456")) {
            type = TypeTva.DEDUCTIBLE_BIENS_SERVICES;
        } else if (v.startsWith("4457")) {
            type = TypeTva.COLLECTEE;
        } else if (v.startsWith("44551")) {
            type = TypeTva.A_DECAISSER;
        } else if (v.startsWith("44567")) {
            type = TypeTva.CREDIT;
        } else if (v.startsWith("44581")) {
            type = TypeTva.ACOMPTE;
        } else if (v.startsWith("44583")) {
            type = TypeTva.REMBOURSEMENT;
        } else {
            type = TypeTva.AUTRE;
        }
        return new FicheTva(type, null);
    }
}
