package com.macompta.application.echange;

import com.macompta.domain.exception.RegleMetierException;

/**
 * Description d'un relevé au format texte à colonnes (CPT-13) : dix colonnes au plus, numérotées
 * à partir de 1, montant obligatoire (une colonne signée, ou une colonne débit et une colonne
 * crédit), lignes de début et de fin ignorées.
 */
public record ConfigurationCsv(
        String separateur,
        int colonneDate,
        int colonneLibelle,
        Integer colonneMontant,
        Integer colonneDebit,
        Integer colonneCredit,
        int lignesDebutIgnorees,
        int lignesFinIgnorees,
        String formatDate) {

    public static final int COLONNES_MAX = 10;

    public ConfigurationCsv {
        separateur = separateur == null || separateur.isEmpty() ? ";" : separateur;
        if ("\\t".equals(separateur) || "TAB".equalsIgnoreCase(separateur)) {
            separateur = "\t";
        }
        formatDate = formatDate == null || formatDate.isBlank() ? "dd/MM/yyyy" : formatDate;
        verifier(colonneDate, "date");
        verifier(colonneLibelle, "libellé");
        boolean signe = colonneMontant != null;
        boolean separe = colonneDebit != null && colonneCredit != null;
        if (!signe && !separe) {
            throw new RegleMetierException("Format texte : la colonne du montant (ou les colonnes débit et crédit) est obligatoire");
        }
        if (signe) {
            verifier(colonneMontant, "montant");
        }
        if (separe) {
            verifier(colonneDebit, "débit");
            verifier(colonneCredit, "crédit");
        }
        if (lignesDebutIgnorees < 0 || lignesFinIgnorees < 0) {
            throw new RegleMetierException("Format texte : nombre de lignes ignorées négatif");
        }
    }

    public static ConfigurationCsv parDefaut() {
        return new ConfigurationCsv(";", 1, 2, 3, null, null, 1, 0, "dd/MM/yyyy");
    }

    private static void verifier(Integer colonne, String nom) {
        if (colonne == null || colonne < 1 || colonne > COLONNES_MAX) {
            throw new RegleMetierException("Format texte : colonne " + nom + " entre 1 et " + COLONNES_MAX);
        }
    }
}
