package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;
import java.util.UUID;

/**
 * Exercice comptable : douze mois en général, vingt-quatre au plus. Un exercice clôturé
 * n'est consultable qu'en lecture seule (RG-15).
 */
public record Exercice(UUID id, LocalDate debut, LocalDate fin, boolean cloture) {

    public Exercice {
        Objects.requireNonNull(id, "id");
        if (debut == null || fin == null) {
            throw new RegleMetierException("Les dates de début et de fin de l'exercice sont obligatoires");
        }
        if (!fin.isAfter(debut)) {
            throw new RegleMetierException("La fin de l'exercice doit suivre son début");
        }
        if (!fin.isBefore(debut.plusMonths(24))) {
            throw new RegleMetierException("Un exercice dure vingt-quatre mois au plus");
        }
    }

    public static Exercice ouvrir(LocalDate debut, LocalDate fin) {
        return new Exercice(UUID.randomUUID(), debut, fin, false);
    }

    public boolean contient(LocalDate date) {
        return !date.isBefore(debut) && !date.isAfter(fin);
    }

    /** Exercice suivant, de même durée en mois entiers (douze mois sinon). */
    public Exercice suivant() {
        Period duree = Period.between(debut, fin.plusDays(1));
        long mois = duree.getDays() == 0 ? duree.toTotalMonths() : 12;
        LocalDate debutSuivant = fin.plusDays(1);
        return ouvrir(debutSuivant, debutSuivant.plusMonths(mois).minusDays(1));
    }

    public Exercice cloturer() {
        if (cloture) {
            throw new RegleMetierException("L'exercice est déjà clôturé");
        }
        return new Exercice(id, debut, fin, true);
    }

    public String libelle() {
        return debut.getYear() == fin.getYear() ? String.valueOf(fin.getYear()) : debut.getYear() + "-" + fin.getYear();
    }
}
