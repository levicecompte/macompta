package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Fiche d'un compte client ou fournisseur (CPT-03). */
public record FicheTiers(
        String siret,
        String adresse,
        String codePostal,
        String ville,
        String telephone,
        String email,
        String modePaiement,
        int delaiJours,
        boolean finDeMois,
        BigDecimal encoursAutorise,
        boolean tvaSurDebits,
        boolean relanceAutorisee) {

    public FicheTiers {
        siret = Texte.optionnel(siret, 14, "SIRET");
        if (siret != null && !siret.matches("[0-9]{14}")) {
            throw new RegleMetierException("SIRET : 14 chiffres attendus");
        }
        adresse = Texte.optionnel(adresse, 255, "Adresse");
        codePostal = Texte.optionnel(codePostal, 10, "Code postal");
        ville = Texte.optionnel(ville, 80, "Ville");
        telephone = Texte.optionnel(telephone, 30, "Téléphone");
        email = Texte.optionnel(email, 120, "E-mail");
        modePaiement = Texte.optionnel(modePaiement, ModePaiement.LONGUEUR_CODE, "Mode de paiement");
        if (delaiJours < 0 || delaiJours > 365) {
            throw new RegleMetierException("Délai de paiement : entre 0 et 365 jours");
        }
        encoursAutorise = Texte.montantPositif(encoursAutorise, "Encours autorisé");
    }

    public static FicheTiers vierge() {
        return new FicheTiers(null, null, null, null, null, null, null, 30, false, null, false, true);
    }

    /** Échéance calculée depuis la date d'écriture et les conditions du tiers (RG-10). */
    public LocalDate echeance(LocalDate dateEcriture) {
        LocalDate echeance = dateEcriture.plusDays(delaiJours);
        return finDeMois ? echeance.with(TemporalAdjusters.lastDayOfMonth()) : echeance;
    }
}
