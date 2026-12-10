package com.macompta.domain.model;

public enum TypeJournal {
    ACHATS("Achats"),
    VENTES("Ventes"),
    BANQUE("Banque"),
    CAISSE("Caisse"),
    OPERATIONS_DIVERSES("Opérations diverses"),
    A_NOUVEAUX("À-nouveaux");

    private final String libelle;

    TypeJournal(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estTresorerie() {
        return this == BANQUE || this == CAISSE;
    }
}
