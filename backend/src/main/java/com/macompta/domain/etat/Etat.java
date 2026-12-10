package com.macompta.domain.etat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Édition comptable sous forme de tableau (module 3.9) : colonnes typées et lignes de cellules.
 * Une même forme sert à l'affichage, à l'impression et à l'export CSV.
 */
public record Etat(String code, String titre, String societe, String periode, List<Colonne> colonnes,
                   List<Ligne> lignes, List<String> notes) {

    public Etat {
        Objects.requireNonNull(code, "code");
        colonnes = List.copyOf(colonnes);
        lignes = List.copyOf(lignes);
        notes = List.copyOf(notes);
    }

    /** Type d'affichage d'une colonne. */
    public enum Type { TEXTE, DATE, MONTANT, ENTIER, POURCENT }

    /** Mise en forme d'une ligne : titre de section, sous-total ou total. */
    public enum Style { NORMAL, TITRE, SOUS_TOTAL, TOTAL }

    public record Colonne(String cle, String libelle, Type type) {
    }

    /** Cellules dans l'ordre des colonnes ; une cellule vide vaut null. */
    public record Ligne(Style style, List<Object> cellules) {

        public Ligne {
            cellules = Collections.unmodifiableList(new ArrayList<>(cellules));
        }
    }
}
