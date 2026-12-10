package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.util.Locale;

/** Code analytique alphanumérique de treize caractères, budgétaire ou non (ANA-01). */
public record CodeAnalytique(String code, String libelle, boolean budgetaire) {

    public static final int LONGUEUR_MAX = 13;

    public CodeAnalytique {
        code = code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9_-]{1,13}")) {
            throw new RegleMetierException("Code analytique invalide « " + code + " » : 1 à 13 lettres, chiffres, - ou _");
        }
        libelle = Texte.obligatoire(libelle, 120, "Libellé du code analytique");
    }
}
