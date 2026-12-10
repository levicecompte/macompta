package com.macompta.domain.model;

/** Rôle d'un compte de TVA dans la déclaration (RG-19 : un compte par type et par taux). */
public enum TypeTva {
    COLLECTEE("TVA collectée"),
    DEDUCTIBLE_BIENS_SERVICES("TVA déductible sur biens et services"),
    DEDUCTIBLE_IMMOBILISATIONS("TVA déductible sur immobilisations"),
    A_DECAISSER("TVA à décaisser"),
    CREDIT("Crédit de TVA à reporter"),
    ACOMPTE("Acomptes de TVA (régime simplifié)"),
    REMBOURSEMENT("Remboursement de TVA demandé"),
    AUTRE("Autre compte de TVA");

    private final String libelle;

    TypeTva(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estDeductible() {
        return this == DEDUCTIBLE_BIENS_SERVICES || this == DEDUCTIBLE_IMMOBILISATIONS;
    }
}
