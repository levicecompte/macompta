package com.macompta.domain.model;

/** Journaux comptables usuels. Le nom de la constante est le code du journal. */
public enum Journal {
    AC("Achats"),
    VE("Ventes"),
    BQ("Banque"),
    OD("Opérations diverses");

    private final String libelle;

    Journal(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
