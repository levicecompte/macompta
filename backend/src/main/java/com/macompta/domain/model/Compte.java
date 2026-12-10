package com.macompta.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Compte du plan comptable, avec ses options de saisie et, selon sa catégorie, une fiche
 * tiers (clients, fournisseurs), banque (racine 51) ou TVA (racine 445). Les fiches sans
 * objet pour la catégorie sont ignorées ; celles qui manquent sont créées vierges.
 */
public record Compte(UUID id, NumeroCompte numero, String libelle, OptionsCompte options,
                     FicheTiers tiers, FicheBanque banque, FicheTva tva) {

    public Compte {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(numero, "numero");
        libelle = Libelle.valider(libelle, "du compte");
        CategorieCompte categorie = numero.categorie();
        if (options == null) {
            options = OptionsCompte.parDefaut(categorie);
        }
        tiers = categorie.estTiers() ? Objects.requireNonNullElseGet(tiers, FicheTiers::vierge) : null;
        banque = categorie == CategorieCompte.BANQUE ? Objects.requireNonNullElseGet(banque, FicheBanque::vierge) : null;
        tva = categorie == CategorieCompte.TVA ? Objects.requireNonNullElseGet(tva, () -> FicheTva.parDefaut(numero)) : null;
    }

    public static Compte ouvrir(NumeroCompte numero, String libelle) {
        return new Compte(UUID.randomUUID(), numero, libelle, null, null, null, null);
    }

    public Compte modifier(String libelle, OptionsCompte options, FicheTiers tiers, FicheBanque banque, FicheTva tva) {
        return new Compte(id, numero, libelle, options, tiers, banque, tva);
    }

    public int classe() {
        return numero.classe();
    }

    public CategorieCompte categorie() {
        return numero.categorie();
    }
}
