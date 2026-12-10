package com.macompta.domain.model;

/** Paramètres de TVA choisis à la création du dossier (DOS-03). */
public record ParametresTva(boolean assujetti, Regime regime, Exigibilite exigibilite) {

    public enum Regime { REEL, SIMPLIFIE }

    /** TVA exigible à la facturation (débits) ou à l'encaissement. */
    public enum Exigibilite { DEBITS, ENCAISSEMENTS }

    public ParametresTva {
        if (regime == null) {
            regime = Regime.REEL;
        }
        if (exigibilite == null) {
            exigibilite = Exigibilite.DEBITS;
        }
    }

    public static ParametresTva parDefaut() {
        return new ParametresTva(true, Regime.REEL, Exigibilite.DEBITS);
    }
}
