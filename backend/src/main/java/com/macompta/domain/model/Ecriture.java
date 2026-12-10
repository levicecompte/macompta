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
 * Écriture comptable en partie double : au moins deux lignes et
 * total des débits = total des crédits.
 */
public record Ecriture(UUID id, LocalDate date, Journal journal, String libelle, List<LigneEcriture> lignes) {

    public Ecriture {
        Objects.requireNonNull(id, "id");
        if (date == null) {
            throw new RegleMetierException("La date de l'écriture est obligatoire");
        }
        if (journal == null) {
            throw new RegleMetierException("Le journal de l'écriture est obligatoire");
        }
        libelle = Libelle.valider(libelle, "de l'écriture");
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

    public static Ecriture saisir(LocalDate date, Journal journal, String libelle, List<LigneEcriture> lignes) {
        return new Ecriture(UUID.randomUUID(), date, journal, libelle, lignes);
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
