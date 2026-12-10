package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.util.regex.Pattern;

/**
 * Numéro de compte du Plan Comptable Général : 3 à 8 chiffres, le premier
 * chiffre (1 à 8) donnant la classe du compte (6 = charges, 7 = produits...).
 */
public record NumeroCompte(String valeur) {

    private static final Pattern FORMAT = Pattern.compile("[1-8][0-9]{2,7}");

    public NumeroCompte {
        if (valeur == null || !FORMAT.matcher(valeur.strip()).matches()) {
            throw new RegleMetierException(
                    "Numéro de compte invalide « " + valeur + " » : 3 à 8 chiffres, commençant par 1 à 8");
        }
        valeur = valeur.strip();
    }

    public int classe() {
        return valeur.charAt(0) - '0';
    }

    @Override
    public String toString() {
        return valeur;
    }
}
