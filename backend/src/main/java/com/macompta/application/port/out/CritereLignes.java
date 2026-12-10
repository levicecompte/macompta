package com.macompta.application.port.out;

import com.macompta.domain.model.StatutEcriture;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/**
 * Critères communs de sélection des lignes (ETA-02) : période, journal, compte exact ou racine,
 * statuts retenus (écritures validées seules par défaut, RG-14), état de lettrage et de pointage.
 * Une valeur nulle ne filtre pas.
 */
public record CritereLignes(
        LocalDate du,
        LocalDate au,
        Set<StatutEcriture> statuts,
        String journal,
        String racine,
        String compte,
        Boolean lettrees,
        Boolean pointees,
        String analytique) {

    public CritereLignes {
        statuts = statuts == null || statuts.isEmpty() ? EnumSet.allOf(StatutEcriture.class) : EnumSet.copyOf(statuts);
        racine = racine == null || racine.isBlank() ? null : racine.strip().toUpperCase();
        compte = compte == null || compte.isBlank() ? null : compte.strip().toUpperCase();
        journal = journal == null || journal.isBlank() ? null : journal.strip().toUpperCase();
        analytique = analytique == null || analytique.isBlank() ? null : analytique.strip().toUpperCase();
    }

    public static CritereLignes toutes() {
        return new CritereLignes(null, null, null, null, null, null, null, null, null);
    }

    public static CritereLignes periode(LocalDate du, LocalDate au, Set<StatutEcriture> statuts) {
        return new CritereLignes(du, au, statuts, null, null, null, null, null, null);
    }

    public static Set<StatutEcriture> statuts(boolean brouillard, boolean simulation) {
        EnumSet<StatutEcriture> statuts = EnumSet.of(StatutEcriture.VALIDEE);
        if (brouillard) {
            statuts.add(StatutEcriture.BROUILLARD);
        }
        if (simulation) {
            statuts.add(StatutEcriture.SIMULATION);
        }
        return statuts;
    }

    public CritereLignes surCompte(String numero) {
        return new CritereLignes(du, au, statuts, journal, null, numero, lettrees, pointees, analytique);
    }

    public CritereLignes surRacine(String prefixe) {
        return new CritereLignes(du, au, statuts, journal, prefixe, compte, lettrees, pointees, analytique);
    }

    public CritereLignes entre(LocalDate debut, LocalDate fin) {
        return new CritereLignes(debut, fin, statuts, journal, racine, compte, lettrees, pointees, analytique);
    }

    public CritereLignes nonLettrees() {
        return new CritereLignes(du, au, statuts, journal, racine, compte, false, pointees, analytique);
    }

    public CritereLignes nonPointees() {
        return new CritereLignes(du, au, statuts, journal, racine, compte, lettrees, false, analytique);
    }
}
