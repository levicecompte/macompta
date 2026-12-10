package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Ligne d'écriture (SAI-01) : un débit ou un crédit (jamais les deux), strictement positif,
 * avec au plus deux décimales, et les zones facultatives de saisie. Le code de lettrage
 * (AA, AB...) et la date de pointage sont posés après coup par le lettrage et le rapprochement.
 */
public record LigneEcriture(
        UUID id,
        NumeroCompte compte,
        String libelle,
        BigDecimal debit,
        BigDecimal credit,
        LocalDate echeance,
        String modePaiement,
        String reference,
        String analytique,
        BigDecimal quantite,
        String lettrage,
        LocalDate pointage) {

    static final BigDecimal MONTANT_MAX = new BigDecimal("9999999999999.99");
    public static final int LONGUEUR_REFERENCE = 15;

    public LigneEcriture {
        if (id == null) {
            id = UUID.randomUUID();
        }
        Objects.requireNonNull(compte, "compte");
        debit = normaliser(debit, compte);
        credit = normaliser(credit, compte);
        boolean auDebit = debit.signum() > 0;
        boolean auCredit = credit.signum() > 0;
        if (auDebit == auCredit) {
            throw new RegleMetierException(
                    "Ligne sur le compte " + compte + " : renseigner soit un débit, soit un crédit (strictement positif)");
        }
        libelle = Texte.optionnel(libelle, Libelle.LONGUEUR_MAX, "Libellé de ligne");
        modePaiement = Texte.optionnel(modePaiement, ModePaiement.LONGUEUR_CODE, "Mode de paiement");
        reference = Texte.optionnel(reference, LONGUEUR_REFERENCE, "Référence de pointage/lettrage");
        analytique = Texte.optionnel(analytique, CodeAnalytique.LONGUEUR_MAX, "Code analytique");
        lettrage = Texte.optionnel(lettrage, 4, "Code de lettrage");
        if (quantite != null) {
            try {
                quantite = quantite.setScale(3, RoundingMode.UNNECESSARY);
            } catch (ArithmeticException e) {
                throw new RegleMetierException("Ligne sur le compte " + compte + " : quantité à trois décimales au maximum");
            }
        }
    }

    public LigneEcriture(NumeroCompte compte, BigDecimal debit, BigDecimal credit) {
        this(null, compte, null, debit, credit, null, null, null, null, null, null, null);
    }

    public static LigneEcriture debit(NumeroCompte compte, BigDecimal montant) {
        return new LigneEcriture(compte, montant, BigDecimal.ZERO);
    }

    public static LigneEcriture credit(NumeroCompte compte, BigDecimal montant) {
        return new LigneEcriture(compte, BigDecimal.ZERO, montant);
    }

    /** Débit moins crédit : positif pour un mouvement débiteur. */
    public BigDecimal solde() {
        return debit.subtract(credit);
    }

    public BigDecimal montant() {
        return debit.signum() > 0 ? debit : credit;
    }

    public boolean estAuDebit() {
        return debit.signum() > 0;
    }

    public boolean estLettree() {
        return lettrage != null;
    }

    public boolean estPointee() {
        return pointage != null;
    }

    /** Ligne de sens inverse, sans lettrage ni pointage (contrepassation). */
    public LigneEcriture inversee() {
        return new LigneEcriture(null, compte, libelle, credit, debit, echeance, modePaiement, reference,
                analytique, quantite, null, null);
    }

    /** Même montant et même sens sur un autre compte (réimputation). */
    public LigneEcriture surCompte(NumeroCompte autre) {
        return new LigneEcriture(null, autre, libelle, debit, credit, echeance, modePaiement, reference,
                analytique, quantite, null, null);
    }

    public LigneEcriture avecLibelle(String nouveauLibelle) {
        return new LigneEcriture(id, compte, nouveauLibelle, debit, credit, echeance, modePaiement, reference,
                analytique, quantite, lettrage, pointage);
    }

    public LigneEcriture avecEcheance(LocalDate nouvelleEcheance) {
        return new LigneEcriture(id, compte, libelle, debit, credit, nouvelleEcheance, modePaiement, reference,
                analytique, quantite, lettrage, pointage);
    }

    public LigneEcriture avecAnalytique(String code) {
        return new LigneEcriture(id, compte, libelle, debit, credit, echeance, modePaiement, reference,
                code, quantite, lettrage, pointage);
    }

    public LigneEcriture avecPointage(LocalDate date) {
        return new LigneEcriture(id, compte, libelle, debit, credit, echeance, modePaiement, reference,
                analytique, quantite, lettrage, date);
    }

    private static BigDecimal normaliser(BigDecimal montant, NumeroCompte compte) {
        if (montant == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (montant.signum() < 0) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : montant négatif interdit");
        }
        if (montant.compareTo(MONTANT_MAX) > 0) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : montant trop élevé");
        }
        try {
            return montant.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new RegleMetierException("Ligne sur le compte " + compte + " : deux décimales au maximum");
        }
    }
}
