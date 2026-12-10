package com.macompta.infrastructure.adapter.in.web.dto;

import com.macompta.application.port.in.SaisirEcritureUseCase;
import com.macompta.domain.model.Journal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SaisirEcritureRequest(
        @NotNull(message = "La date est obligatoire")
        LocalDate date,
        @NotNull(message = "Le journal est obligatoire (AC, VE, BQ ou OD)")
        Journal journal,
        @NotBlank(message = "Le libellé est obligatoire")
        @Size(max = 255, message = "255 caractères au maximum")
        String libelle,
        @NotNull(message = "Les lignes sont obligatoires")
        @Size(min = 2, message = "Une écriture comporte au moins deux lignes")
        List<@Valid @NotNull Ligne> lignes) {

    public record Ligne(
            @NotBlank(message = "Le compte est obligatoire")
            String compte,
            BigDecimal debit,
            BigDecimal credit) {
    }

    public SaisirEcritureUseCase.Commande versCommande() {
        return new SaisirEcritureUseCase.Commande(date, journal, libelle, lignes.stream()
                .map(l -> new SaisirEcritureUseCase.Ligne(l.compte(), l.debit(), l.credit()))
                .toList());
    }
}
