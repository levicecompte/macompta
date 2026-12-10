package com.macompta.infrastructure.adapter.in.web.dto;

import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record EcritureResponse(
        UUID id,
        LocalDate date,
        Journal journal,
        String libelle,
        List<Ligne> lignes,
        BigDecimal totalDebit,
        BigDecimal totalCredit) {

    public record Ligne(String compte, BigDecimal debit, BigDecimal credit) {
    }

    public static EcritureResponse depuis(Ecriture ecriture) {
        return new EcritureResponse(
                ecriture.id(),
                ecriture.date(),
                ecriture.journal(),
                ecriture.libelle(),
                ecriture.lignes().stream()
                        .map(l -> new Ligne(l.compte().valeur(), l.debit(), l.credit()))
                        .toList(),
                ecriture.totalDebit(),
                ecriture.totalCredit());
    }
}
