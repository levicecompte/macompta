package com.macompta.domain.model;

import com.macompta.domain.exception.EcritureDesequilibreeException;
import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * Mouvement comptable en partie double (RG-01) : au moins deux lignes et total des débits égal
 * au total des crédits. Brouillard et simulation restent modifiables ; une écriture validée est
 * définitive et porte un numéro de mouvement (RG-04, RG-05). Une écriture validée ne se corrige
 * que par contrepassation ou réimputation (RG-06).
 */
public record Ecriture(
        UUID id,
        Long numeroMouvement,
        String journal,
        LocalDate date,
        String piece,
        String libelle,
        StatutEcriture statut,
        List<LigneEcriture> lignes,
        UUID origine) {

    public static final int LONGUEUR_PIECE = 15;

    public Ecriture {
        Objects.requireNonNull(id, "id");
        if (date == null) {
            throw new RegleMetierException("La date de l'écriture est obligatoire");
        }
        if (journal == null) {
            throw new RegleMetierException("Le journal de l'écriture est obligatoire");
        }
        journal = Journal.validerCode(journal);
        piece = Texte.optionnel(piece, LONGUEUR_PIECE, "N° de pièce");
        libelle = Libelle.valider(libelle, "de l'écriture");
        if (statut == null) {
            statut = StatutEcriture.BROUILLARD;
        }
        if (numeroMouvement != null && statut != StatutEcriture.VALIDEE) {
            throw new RegleMetierException("Seule une écriture validée porte un numéro de mouvement");
        }
        if (lignes == null || lignes.size() < 2) {
            throw new RegleMetierException("Une écriture comporte au moins deux lignes");
        }
        lignes = List.copyOf(lignes);
        BigDecimal totalDebit = somme(lignes, LigneEcriture::debit);
        BigDecimal totalCredit = somme(lignes, LigneEcriture::credit);
        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new EcritureDesequilibreeException(totalDebit, totalCredit);
        }
    }

    public static Ecriture saisir(String journal, LocalDate date, String piece, String libelle,
                                  StatutEcriture statut, List<LigneEcriture> lignes) {
        return new Ecriture(UUID.randomUUID(), null, journal, date, piece, libelle, statut, lignes, null);
    }

    /** Raccourci pour une écriture en brouillard sans pièce. */
    public static Ecriture saisir(LocalDate date, String journal, String libelle, List<LigneEcriture> lignes) {
        return saisir(journal, date, null, libelle, StatutEcriture.BROUILLARD, lignes);
    }

    /** Remplace le contenu d'une écriture non validée en conservant son identifiant. */
    public Ecriture modifier(String nouveauJournal, LocalDate nouvelleDate, String nouvellePiece, String nouveauLibelle,
                             StatutEcriture nouveauStatut, List<LigneEcriture> nouvellesLignes) {
        exigerModifiable();
        exigerNiLettreeNiPointee("modifiée");
        return new Ecriture(id, null, nouveauJournal, nouvelleDate, nouvellePiece, nouveauLibelle, nouveauStatut,
                nouvellesLignes, origine);
    }

    public Ecriture valider(long numero) {
        exigerModifiable();
        return new Ecriture(id, numero, journal, date, piece, libelle, StatutEcriture.VALIDEE, lignes, origine);
    }

    /**
     * Mouvement de sens inverse qui neutralise celui-ci (ECR-04). Interdit si une ligne est lettrée
     * ou pointée (RG-07).
     */
    public Ecriture contrepassation(LocalDate dateContrepassation, String journalContrepassation, String libelleContrepassation,
                                    StatutEcriture statutContrepassation) {
        exigerNiLettreeNiPointee("contrepassée");
        String libelleParDefaut = numeroMouvement != null
                ? "Contrepassation du Mvt n° " + numeroMouvement
                : "Contrepassation de « " + libelle + " »";
        String libelleFinal = libelleContrepassation == null || libelleContrepassation.isBlank()
                ? libelleParDefaut : libelleContrepassation;
        if (libelleFinal.length() > Libelle.LONGUEUR_MAX) {
            libelleFinal = libelleFinal.substring(0, Libelle.LONGUEUR_MAX);
        }
        return new Ecriture(UUID.randomUUID(), null,
                journalContrepassation == null ? Journal.OPERATIONS_DIVERSES : journalContrepassation,
                dateContrepassation, piece, libelleFinal,
                statutContrepassation == null ? StatutEcriture.BROUILLARD : statutContrepassation,
                lignes.stream().map(LigneEcriture::inversee).toList(), id);
    }

    public boolean estValidee() {
        return statut == StatutEcriture.VALIDEE;
    }

    public boolean estLettreeOuPointee() {
        return lignes.stream().anyMatch(l -> l.estLettree() || l.estPointee());
    }

    public void exigerModifiable() {
        if (!statut.estModifiable()) {
            throw new RegleMetierException("Le mouvement n° " + numeroMouvement
                    + " est validé : il ne se corrige que par contrepassation ou réimputation");
        }
    }

    private void exigerNiLettreeNiPointee(String operation) {
        if (estLettreeOuPointee()) {
            throw new RegleMetierException("Une écriture lettrée ou pointée ne peut pas être " + operation
                    + " : délettrez ou dépointez d'abord ses lignes");
        }
    }

    public BigDecimal totalDebit() {
        return somme(lignes, LigneEcriture::debit);
    }

    public BigDecimal totalCredit() {
        return somme(lignes, LigneEcriture::credit);
    }

    public List<NumeroCompte> comptesMouvementes() {
        return lignes.stream().map(LigneEcriture::compte).distinct().toList();
    }

    private static BigDecimal somme(List<LigneEcriture> lignes, Function<LigneEcriture, BigDecimal> montant) {
        return lignes.stream().map(montant).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
