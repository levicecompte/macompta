package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;

/** Coordonnées de la société et de son expert-comptable. */
public record Societe(
        String raisonSociale,
        String formeJuridique,
        BigDecimal capital,
        String rcs,
        String siret,
        String codeApe,
        String adresse,
        String codePostal,
        String ville,
        String telephone,
        String email,
        String expertNom,
        String expertEmail,
        String expertTelephone) {

    public Societe {
        raisonSociale = Texte.obligatoire(raisonSociale, 120, "Raison sociale");
        formeJuridique = Texte.optionnel(formeJuridique, 60, "Forme juridique");
        capital = Texte.montantPositif(capital, "Capital");
        rcs = Texte.optionnel(rcs, 60, "RCS");
        siret = Texte.optionnel(siret == null ? null : siret.replace(" ", ""), 14, "SIRET");
        if (siret != null && !siret.matches("[0-9]{14}")) {
            throw new RegleMetierException("SIRET : 14 chiffres attendus");
        }
        codeApe = Texte.optionnel(codeApe, 6, "Code APE");
        adresse = Texte.optionnel(adresse, 255, "Adresse");
        codePostal = Texte.optionnel(codePostal, 10, "Code postal");
        ville = Texte.optionnel(ville, 80, "Ville");
        telephone = Texte.optionnel(telephone, 30, "Téléphone");
        email = Texte.optionnel(email, 120, "E-mail");
        expertNom = Texte.optionnel(expertNom, 120, "Expert-comptable");
        expertEmail = Texte.optionnel(expertEmail, 120, "E-mail de l'expert-comptable");
        expertTelephone = Texte.optionnel(expertTelephone, 30, "Téléphone de l'expert-comptable");
    }

    public static Societe nommee(String raisonSociale) {
        return new Societe(raisonSociale, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    /** SIREN : les neuf premiers chiffres du SIRET (nom du fichier FEC). */
    public String siren() {
        return siret == null ? null : siret.substring(0, 9);
    }

    /** Les lettres de relance exigent forme juridique, capital et RCS (ETA-09). */
    public boolean mentionsLegalesCompletes() {
        return formeJuridique != null && capital != null && rcs != null;
    }

    public Societe sansExpert() {
        return new Societe(raisonSociale, formeJuridique, capital, rcs, siret, codeApe, adresse, codePostal, ville,
                telephone, email, null, null, null);
    }
}
