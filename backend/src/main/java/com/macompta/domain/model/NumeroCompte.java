package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Numéro de compte du Plan Comptable Général : une racine de trois chiffres (le premier,
 * de 1 à 8, donne la classe) suivie d'au plus huit chiffres ou lettres majuscules, pour les
 * comptes de tiers alphanumériques (411DUPONT). Onze caractères au plus, comme le format XImport.
 */
public record NumeroCompte(String valeur) implements Comparable<NumeroCompte> {

    public static final int LONGUEUR_MAX = 11;
    private static final Pattern FORMAT = Pattern.compile("[1-8][0-9]{2}[0-9A-Z]{0,8}");

    public NumeroCompte {
        String normalise = valeur == null ? "" : valeur.strip().toUpperCase(Locale.ROOT);
        if (!FORMAT.matcher(normalise).matches()) {
            throw new RegleMetierException("Numéro de compte invalide « " + valeur
                    + " » : 3 à 11 caractères, trois chiffres en tête (classe 1 à 8), puis chiffres ou lettres");
        }
        valeur = normalise;
    }

    /** Numéro facultatif : null ou vide donne null. */
    public static NumeroCompte optionnel(String valeur) {
        return valeur == null || valeur.isBlank() ? null : new NumeroCompte(valeur);
    }

    public int classe() {
        return valeur.charAt(0) - '0';
    }

    public boolean commencePar(String racine) {
        return racine == null || valeur.startsWith(racine.strip().toUpperCase(Locale.ROOT));
    }

    public CategorieCompte categorie() {
        return CategorieCompte.de(this);
    }

    /** Vrai pour les comptes de bilan (classes 1 à 5), reportés en à-nouveaux à la clôture. */
    public boolean estDeBilan() {
        return classe() <= 5;
    }

    /** Vrai pour les comptes de gestion (classes 6 et 7), soldés dans le résultat. */
    public boolean estDeGestion() {
        return classe() == 6 || classe() == 7;
    }

    @Override
    public int compareTo(NumeroCompte autre) {
        return valeur.compareTo(autre.valeur);
    }

    @Override
    public String toString() {
        return valeur;
    }
}
