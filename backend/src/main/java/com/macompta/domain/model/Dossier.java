package com.macompta.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Dossier comptable d'une société (un dossier par société). */
public record Dossier(UUID id, Societe societe, ParametresComptables comptabilite, ParametresTva tva,
                      boolean demonstration, boolean protege) {

    public Dossier {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(societe, "societe");
        comptabilite = Objects.requireNonNullElseGet(comptabilite, ParametresComptables::parDefaut);
        tva = Objects.requireNonNullElseGet(tva, ParametresTva::parDefaut);
    }

    public static Dossier creer(Societe societe, ParametresComptables comptabilite, ParametresTva tva, boolean demonstration) {
        return new Dossier(UUID.randomUUID(), societe, comptabilite, tva, demonstration, false);
    }

    public Dossier modifier(Societe nouvelleSociete, ParametresComptables nouvelleComptabilite, ParametresTva nouvelleTva) {
        return new Dossier(id, nouvelleSociete, nouvelleComptabilite, nouvelleTva, demonstration, protege);
    }
}
