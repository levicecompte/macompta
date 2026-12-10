package com.macompta.domain.model;

/**
 * Codes de lettrage alphabétiques successifs d'un compte (RG-13) : AA, AB... AZ, BA... ZZ,
 * puis AAA, AAB... sur trois lettres.
 */
public final class CodeLettrage {

    private static final int DEUX_LETTRES = 26 * 26;

    private CodeLettrage() {
    }

    /** Code de rang n, n commençant à 0 (0 → AA, 1 → AB, 676 → AAA). */
    public static String deRang(int rang) {
        if (rang < 0) {
            throw new IllegalArgumentException("rang négatif");
        }
        if (rang < DEUX_LETTRES) {
            return lettres(rang, 2);
        }
        return lettres(rang - DEUX_LETTRES, 3);
    }

    private static String lettres(int valeur, int longueur) {
        char[] code = new char[longueur];
        for (int i = longueur - 1; i >= 0; i--) {
            code[i] = (char) ('A' + valeur % 26);
            valeur /= 26;
        }
        return new String(code);
    }
}
