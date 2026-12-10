package com.macompta.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Déclaration de TVA enregistrée (TVA-01) : type, période, montants et détail ligne à ligne de
 * l'état préparatoire, avec l'écriture de liquidation éventuellement générée (TVA-03).
 */
public record DeclarationTva(
        UUID id,
        Type type,
        LocalDate debut,
        LocalDate fin,
        BigDecimal tvaCollectee,
        BigDecimal tvaDeductible,
        BigDecimal creditAnterieur,
        BigDecimal tvaDue,
        BigDecimal creditAReporter,
        String detail,
        UUID ecritureId,
        Instant creeLe) {

    public enum Type { CA3, CA12, ACOMPTE }
}
