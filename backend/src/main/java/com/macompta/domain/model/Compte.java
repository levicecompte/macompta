package com.macompta.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Compte du plan comptable. */
public record Compte(UUID id, NumeroCompte numero, String libelle) {

    public Compte {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(numero, "numero");
        libelle = Libelle.valider(libelle, "du compte");
    }

    public static Compte ouvrir(NumeroCompte numero, String libelle) {
        return new Compte(UUID.randomUUID(), numero, libelle);
    }

    public int classe() {
        return numero.classe();
    }
}
