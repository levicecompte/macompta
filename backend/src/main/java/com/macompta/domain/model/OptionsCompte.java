package com.macompta.domain.model;

/**
 * Options d'un compte (CPT-02). Échéance, référence de lettrage et quantité ne sont saisissables
 * que si l'option correspondante est active (RG-09).
 */
public record OptionsCompte(
        boolean saisieAutorisee,
        boolean lettrable,
        boolean pointable,
        boolean echeance,
        boolean quantite,
        boolean exonereTva,
        String analytiqueDefaut,
        NumeroCompte compteTvaDefaut,
        NumeroCompte contrepartieDefaut) {

    public OptionsCompte {
        analytiqueDefaut = Texte.optionnel(analytiqueDefaut, CodeAnalytique.LONGUEUR_MAX, "Code analytique par défaut");
    }

    /** Options proposées à la création d'un compte, selon sa catégorie. */
    public static OptionsCompte parDefaut(CategorieCompte categorie) {
        boolean tiers = categorie.estTiers();
        return new OptionsCompte(true, tiers, categorie.estTresorerie(), tiers, false, false, null, null, null);
    }

    public OptionsCompte avecTvaEtContrepartie(NumeroCompte compteTva, NumeroCompte contrepartie) {
        return new OptionsCompte(saisieAutorisee, lettrable, pointable, echeance, quantite, exonereTva,
                analytiqueDefaut, compteTva, contrepartie);
    }
}
