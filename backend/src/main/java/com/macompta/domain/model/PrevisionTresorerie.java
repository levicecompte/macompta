package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Recette (montant positif) ou dépense (négatif) prévue un mois donné, saisie à la main (TRE-01). */
public record PrevisionTresorerie(UUID id, LocalDate mois, String libelle, BigDecimal montant) {

    public PrevisionTresorerie {
        Objects.requireNonNull(id, "id");
        if (mois == null) {
            throw new RegleMetierException("Le mois de la prévision est obligatoire");
        }
        mois = mois.withDayOfMonth(1);
        libelle = Texte.obligatoire(libelle, 120, "Libellé de la prévision");
        if (montant == null || montant.signum() == 0) {
            throw new RegleMetierException("Le montant de la prévision est obligatoire et non nul");
        }
        montant = montant.setScale(2, RoundingMode.HALF_UP);
    }
}
