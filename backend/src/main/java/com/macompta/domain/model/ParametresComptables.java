package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Paramètres comptables du dossier : monnaie et décimales (DOS-04), compte d'attente (RG-02),
 * ventilation analytique obligatoire (ANA-05), taux de pénalités et indemnité forfaitaire de
 * recouvrement (ETA-10).
 */
public record ParametresComptables(
        String monnaie,
        int decimales,
        NumeroCompte compteAttente,
        boolean analytiqueObligatoire,
        BigDecimal tauxPenalites,
        BigDecimal indemniteRecouvrement) {

    public static final NumeroCompte COMPTE_ATTENTE_PAR_DEFAUT = new NumeroCompte("471000");

    public ParametresComptables {
        monnaie = monnaie == null || monnaie.isBlank() ? "EUR" : monnaie.strip().toUpperCase(Locale.ROOT);
        if (!monnaie.matches("[A-Z]{3}")) {
            throw new RegleMetierException("Monnaie : code ISO 4217 de trois lettres (EUR, CHF...)");
        }
        if (decimales < 0 || decimales > 2) {
            throw new RegleMetierException("Nombre de décimales : 0, 1 ou 2");
        }
        if (compteAttente == null) {
            compteAttente = COMPTE_ATTENTE_PAR_DEFAUT;
        }
        tauxPenalites = tauxPenalites == null ? new BigDecimal("10.0000") : tauxPenalites.setScale(4, RoundingMode.HALF_UP);
        if (tauxPenalites.signum() < 0) {
            throw new RegleMetierException("Taux des pénalités de retard négatif");
        }
        indemniteRecouvrement = indemniteRecouvrement == null
                ? new BigDecimal("40.00") : Texte.montantPositif(indemniteRecouvrement, "Indemnité de recouvrement");
    }

    public static ParametresComptables parDefaut() {
        return new ParametresComptables("EUR", 2, COMPTE_ATTENTE_PAR_DEFAUT, false, null, null);
    }

    /** Un montant respecte le nombre de décimales de la monnaie du dossier. */
    public void verifierDecimales(BigDecimal montant) {
        if (montant != null && montant.stripTrailingZeros().scale() > decimales) {
            throw new RegleMetierException("Le dossier est tenu avec " + decimales + " décimale(s) : montant "
                    + montant.toPlainString() + " refusé");
        }
    }
}
