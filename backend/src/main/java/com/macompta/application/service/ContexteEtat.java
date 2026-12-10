package com.macompta.application.service;

import com.macompta.application.port.in.EtatsUseCase.Critere;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.StatutEcriture;

import java.time.LocalDate;
import java.util.Set;

/**
 * Sélection résolue d'une édition : dossier, exercice, période, date de référence des états de
 * tiers et statuts d'écritures retenus.
 */
record ContexteEtat(Dossier dossier, Exercice exercice, LocalDate du, LocalDate au, LocalDate reference,
                    Set<StatutEcriture> statuts, Critere critere) {

    static ContexteEtat resoudre(Dossier dossier, Exercice exercice, LocalDate aujourdhui, Critere critere,
                                 Set<StatutEcriture> statuts) {
        LocalDate du = critere.du() != null ? critere.du() : exercice.debut();
        LocalDate au = critere.au() != null ? critere.au() : exercice.fin();
        if (au.isBefore(du)) {
            throw new RegleMetierException("La fin de la période précède son début");
        }
        LocalDate reference = critere.au() != null ? critere.au() : aujourdhui;
        return new ContexteEtat(dossier, exercice, du, au, reference, statuts, critere);
    }

    String societe() {
        return dossier.societe().raisonSociale();
    }

    String periode() {
        return "Du " + Dates.fr(du) + " au " + Dates.fr(au) + " — " + natureEcritures();
    }

    String natureEcritures() {
        boolean brouillard = statuts.contains(StatutEcriture.BROUILLARD);
        boolean simulation = statuts.contains(StatutEcriture.SIMULATION);
        boolean validee = statuts.contains(StatutEcriture.VALIDEE);
        StringBuilder texte = new StringBuilder();
        if (validee) {
            texte.append("écritures validées");
        }
        if (brouillard) {
            texte.append(texte.isEmpty() ? "brouillard" : " + brouillard");
        }
        if (simulation) {
            texte.append(texte.isEmpty() ? "simulations" : " + simulations");
        }
        return texte.toString();
    }

    /** Critère de lignes sur la période de l'édition. */
    CritereLignes lignes() {
        return lignes(du, au);
    }

    CritereLignes lignes(LocalDate debut, LocalDate fin) {
        return new CritereLignes(debut, fin, statuts, critere.journal(), critere.racine(), critere.compte(),
                null, null, null);
    }

    /** Lignes de l'exercice jusqu'à la date de référence : base des états de tiers. */
    CritereLignes lignesExercice(String racine) {
        return new CritereLignes(exercice.debut(), reference, statuts, critere.journal(), racine, critere.compte(),
                null, null, null);
    }
}
