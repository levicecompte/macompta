package com.macompta.domain.model;

import java.util.List;
import java.util.Locale;

/** Mode de paiement proposé en saisie (CPT-12). */
public record ModePaiement(String code, String libelle) {

    public static final int LONGUEUR_CODE = 6;

    public ModePaiement {
        code = Texte.obligatoire(code == null ? null : code.toUpperCase(Locale.ROOT), LONGUEUR_CODE, "Code du mode de paiement");
        libelle = Texte.obligatoire(libelle, 60, "Libellé du mode de paiement");
    }

    public static List<ModePaiement> usuels() {
        return List.of(new ModePaiement("CHQ", "Chèque"), new ModePaiement("VIR", "Virement"),
                new ModePaiement("CB", "Carte bancaire"), new ModePaiement("ESP", "Espèces"),
                new ModePaiement("PRLV", "Prélèvement"), new ModePaiement("LCR", "Effet de commerce"));
    }
}
