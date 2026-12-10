package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.util.Locale;

/** Coordonnées d'un compte de banque (CPT-07). */
public record FicheBanque(
        String iban,
        String bic,
        String domiciliation,
        String titulaire,
        BigDecimal decouvertAutorise,
        String configurationImport) {

    public FicheBanque {
        iban = Texte.optionnel(iban == null ? null : iban.replace(" ", "").toUpperCase(Locale.ROOT), 34, "IBAN");
        if (iban != null && !ibanValide(iban)) {
            throw new RegleMetierException("IBAN invalide (clé de contrôle incorrecte)");
        }
        bic = Texte.optionnel(bic == null ? null : bic.toUpperCase(Locale.ROOT), 11, "BIC");
        if (bic != null && !bic.matches("[A-Z0-9]{8}([A-Z0-9]{3})?")) {
            throw new RegleMetierException("BIC : 8 ou 11 caractères alphanumériques");
        }
        domiciliation = Texte.optionnel(domiciliation, 120, "Domiciliation");
        titulaire = Texte.optionnel(titulaire, 120, "Titulaire");
        decouvertAutorise = Texte.montantPositif(decouvertAutorise, "Découvert autorisé");
        configurationImport = Texte.optionnel(configurationImport, 2000, "Format d'import");
    }

    public static FicheBanque vierge() {
        return new FicheBanque(null, null, null, null, null, null);
    }

    /** RIB : banque, guichet, compte et clé, extraits d'un IBAN français. */
    public String rib() {
        if (iban == null || !iban.startsWith("FR") || iban.length() != 27) {
            return null;
        }
        return iban.substring(4, 9) + " " + iban.substring(9, 14) + " " + iban.substring(14, 25) + " " + iban.substring(25);
    }

    /** Contrôle ISO 13616 : lettres converties en nombres, modulo 97 égal à 1. */
    static boolean ibanValide(String iban) {
        if (!iban.matches("[A-Z]{2}[0-9]{2}[A-Z0-9]{10,30}")) {
            return false;
        }
        String reordonne = iban.substring(4) + iban.substring(0, 4);
        int reste = 0;
        for (char c : reordonne.toCharArray()) {
            int valeur = Character.isDigit(c) ? c - '0' : c - 'A' + 10;
            reste = valeur >= 10 ? (reste * 100 + valeur) % 97 : (reste * 10 + valeur) % 97;
        }
        return reste == 1;
    }
}
