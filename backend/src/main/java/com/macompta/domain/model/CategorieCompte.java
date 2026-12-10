package com.macompta.domain.model;

/** Catégorie d'un compte, déduite de sa racine dans le Plan Comptable Général. */
public enum CategorieCompte {
    CAPITAUX("Capitaux"),
    IMMOBILISATION("Immobilisations"),
    STOCK("Stocks"),
    CLIENT("Clients"),
    FOURNISSEUR("Fournisseurs"),
    TVA("TVA"),
    TIERS("Autres tiers"),
    BANQUE("Banques"),
    CAISSE("Caisses"),
    FINANCIER("Autres comptes financiers"),
    CHARGE("Charges"),
    PRODUIT("Produits"),
    SPECIAL("Comptes spéciaux");

    private final String libelle;

    CategorieCompte(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estTiers() {
        return this == CLIENT || this == FOURNISSEUR;
    }

    public boolean estTresorerie() {
        return this == BANQUE || this == CAISSE;
    }

    static CategorieCompte de(NumeroCompte numero) {
        String v = numero.valeur();
        if (v.startsWith("40")) {
            return FOURNISSEUR;
        }
        if (v.startsWith("41")) {
            return CLIENT;
        }
        if (v.startsWith("445")) {
            return TVA;
        }
        if (v.startsWith("51")) {
            return BANQUE;
        }
        if (v.startsWith("53")) {
            return CAISSE;
        }
        return switch (numero.classe()) {
            case 1 -> CAPITAUX;
            case 2 -> IMMOBILISATION;
            case 3 -> STOCK;
            case 4 -> TIERS;
            case 5 -> FINANCIER;
            case 6 -> CHARGE;
            case 7 -> PRODUIT;
            default -> SPECIAL;
        };
    }
}
