package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.util.List;
import java.util.Locale;

/**
 * Journal comptable paramétrable (CPT-10) : code de deux caractères, compte de contrepartie
 * (obligatoire pour la banque et la caisse), numérotation automatique des pièces (RG-11) et
 * contrôle des doublons de pièce.
 */
public record Journal(String code, String libelle, TypeJournal type, NumeroCompte contrepartie,
                      boolean numerotationAuto, long prochainePiece, boolean controleDoublons) {

    public static final String A_NOUVEAUX = "AN";
    public static final String OPERATIONS_DIVERSES = "OD";

    public Journal {
        code = validerCode(code);
        libelle = Texte.obligatoire(libelle, 60, "Libellé du journal");
        if (type == null) {
            throw new RegleMetierException("Le type du journal est obligatoire");
        }
        if (prochainePiece < 1) {
            throw new RegleMetierException("Le numéro de la prochaine pièce commence à 1");
        }
    }

    public static String validerCode(String code) {
        String normalise = code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
        if (!normalise.matches("[A-Z0-9]{1,2}")) {
            throw new RegleMetierException("Code journal invalide « " + code + " » : 1 ou 2 lettres ou chiffres");
        }
        return normalise;
    }

    /** Journaux créés avec chaque dossier. */
    public static List<Journal> usuels() {
        return List.of(
                new Journal("AC", "Achats", TypeJournal.ACHATS, null, false, 1, true),
                new Journal("VE", "Ventes", TypeJournal.VENTES, null, true, 1, true),
                new Journal("BQ", "Banque", TypeJournal.BANQUE, new NumeroCompte("512000"), false, 1, false),
                new Journal("CA", "Caisse", TypeJournal.CAISSE, new NumeroCompte("530000"), false, 1, false),
                new Journal(OPERATIONS_DIVERSES, "Opérations diverses", TypeJournal.OPERATIONS_DIVERSES, null, false, 1, false),
                new Journal(A_NOUVEAUX, "À-nouveaux", TypeJournal.A_NOUVEAUX, null, false, 1, false));
    }

    /** Pièce formatée sur la prochaine valeur du compteur, par exemple VE000042. */
    public String formaterPiece(long numero) {
        return code + String.format("%06d", numero);
    }
}
