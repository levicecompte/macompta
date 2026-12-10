package com.macompta.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Vue à plat d'une ligne d'écriture avec le contexte de son mouvement, base de tous les états. */
public record LigneComptable(
        UUID ecritureId,
        UUID ligneId,
        Long numeroMouvement,
        String journal,
        LocalDate date,
        String piece,
        String libelleEcriture,
        StatutEcriture statut,
        String compte,
        String libelleCompte,
        String libelle,
        BigDecimal debit,
        BigDecimal credit,
        LocalDate echeance,
        String modePaiement,
        String reference,
        String analytique,
        BigDecimal quantite,
        String lettrage,
        LocalDate pointage,
        LocalDate valideLe) {

    public BigDecimal solde() {
        return debit.subtract(credit);
    }

    /** Libellé de la ligne, à défaut celui de l'écriture (SAI-02). */
    public String libelleAffiche() {
        return libelle != null ? libelle : libelleEcriture;
    }

    public boolean estLettree() {
        return lettrage != null;
    }

    public boolean estPointee() {
        return pointage != null;
    }

    public NumeroCompte numeroCompte() {
        return new NumeroCompte(compte);
    }
}
