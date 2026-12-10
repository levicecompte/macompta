package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Normalisation des zones de saisie facultatives : espaces retirés, vide = null, longueur bornée. */
public final class Texte {

    private Texte() {
    }

    public static String optionnel(String valeur, int longueurMax, String champ) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String nettoye = valeur.strip();
        if (nettoye.length() > longueurMax) {
            throw new RegleMetierException(champ + " : " + longueurMax + " caractères au maximum");
        }
        return nettoye;
    }

    public static String obligatoire(String valeur, int longueurMax, String champ) {
        String nettoye = optionnel(valeur, longueurMax, champ);
        if (nettoye == null) {
            throw new RegleMetierException(champ + " : zone obligatoire");
        }
        return nettoye;
    }

    /** Montant facultatif positif ou nul, arrondi au centime. */
    public static BigDecimal montantPositif(BigDecimal montant, String champ) {
        if (montant == null) {
            return null;
        }
        if (montant.signum() < 0) {
            throw new RegleMetierException(champ + " : montant négatif interdit");
        }
        return montant.setScale(2, RoundingMode.HALF_UP);
    }
}
