package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

/** Règles communes aux libellés (comptes, écritures). */
final class Libelle {

    static final int LONGUEUR_MAX = 255;

    private Libelle() {
    }

    static String valider(String libelle, String champ) {
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierException("Le libellé " + champ + " est obligatoire");
        }
        String nettoye = libelle.strip();
        if (nettoye.length() > LONGUEUR_MAX) {
            throw new RegleMetierException(
                    "Le libellé " + champ + " ne doit pas dépasser " + LONGUEUR_MAX + " caractères");
        }
        return nettoye;
    }
}
