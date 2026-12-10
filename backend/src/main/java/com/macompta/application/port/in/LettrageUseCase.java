package com.macompta.application.port.in;

import com.macompta.domain.model.LigneComptable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : lettrage des comptes de tiers (LET-01 à LET-03, RG-13). */
public interface LettrageUseCase {

    List<LigneComptable> lignes(UUID dossierId, String compte, boolean nonLettreesSeulement);

    /**
     * Affecte un même code aux lignes d'un compte qui se soldent. Un écart éventuel peut être
     * équilibré par une écriture d'OD sur le compte d'écart indiqué (LET-03).
     */
    String lettrer(UUID dossierId, Lettrage lettrage);

    void delettrer(UUID dossierId, String compte, String code);

    ResultatAutomatique automatique(UUID dossierId, Automatique automatique);

    record Lettrage(String compte, List<UUID> lignes, String compteEcart, LocalDate dateEcart) {
    }

    enum Mode { REFERENCE, MONTANT, SOLDE_NUL }

    record Automatique(String racine, Mode mode, LocalDate du, LocalDate au, boolean inclureBrouillard,
                       boolean inclureSimulation) {
    }

    record ResultatAutomatique(int comptes, int groupes, int lignes) {
    }
}
