package com.macompta.application.service;

import com.macompta.domain.etat.Etat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Constructeur de tableau d'édition : garantit une cellule par colonne. */
final class Tableau {

    private final String code;
    private final String titre;
    private final List<Etat.Colonne> colonnes = new ArrayList<>();
    private final List<Etat.Ligne> lignes = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();

    Tableau(String code, String titre) {
        this.code = code;
        this.titre = titre;
    }

    Tableau texte(String cle, String libelle) {
        return colonne(cle, libelle, Etat.Type.TEXTE);
    }

    Tableau date(String cle, String libelle) {
        return colonne(cle, libelle, Etat.Type.DATE);
    }

    Tableau montant(String cle, String libelle) {
        return colonne(cle, libelle, Etat.Type.MONTANT);
    }

    Tableau entier(String cle, String libelle) {
        return colonne(cle, libelle, Etat.Type.ENTIER);
    }

    Tableau pourcent(String cle, String libelle) {
        return colonne(cle, libelle, Etat.Type.POURCENT);
    }

    private Tableau colonne(String cle, String libelle, Etat.Type type) {
        colonnes.add(new Etat.Colonne(cle, libelle, type));
        return this;
    }

    int colonnes() {
        return colonnes.size();
    }

    Tableau ligne(Object... cellules) {
        return ajouter(Etat.Style.NORMAL, cellules);
    }

    Tableau titre(Object... cellules) {
        return ajouter(Etat.Style.TITRE, cellules);
    }

    Tableau sousTotal(Object... cellules) {
        return ajouter(Etat.Style.SOUS_TOTAL, cellules);
    }

    Tableau total(Object... cellules) {
        return ajouter(Etat.Style.TOTAL, cellules);
    }

    Tableau ajouter(Etat.Style style, Object... cellules) {
        if (cellules.length > colonnes.size()) {
            throw new IllegalArgumentException("Trop de cellules pour l'édition " + code);
        }
        List<Object> ligne = new ArrayList<>(Arrays.asList(cellules));
        while (ligne.size() < colonnes.size()) {
            ligne.add(null);
        }
        lignes.add(new Etat.Ligne(style, ligne));
        return this;
    }

    Tableau note(String note) {
        notes.add(note);
        return this;
    }

    boolean estVide() {
        return lignes.isEmpty();
    }

    Etat construire(String societe, String periode) {
        return new Etat(code, titre, societe, periode, colonnes, lignes, notes);
    }

    /** Montant débiteur d'un solde (débit positif), ou null s'il est créditeur ou nul. */
    static BigDecimal debiteur(BigDecimal solde) {
        return solde.signum() > 0 ? solde : null;
    }

    /** Montant créditeur d'un solde (débit positif), ou null s'il est débiteur ou nul. */
    static BigDecimal crediteur(BigDecimal solde) {
        return solde.signum() < 0 ? solde.negate() : null;
    }
}
