package com.macompta.application.echange;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Opération d'un relevé bancaire, vue du titulaire du compte : un montant positif est un
 * crédit du relevé (encaissement, débit du compte 512), un montant négatif un débit (paiement).
 */
public record OperationReleve(LocalDate date, String libelle, BigDecimal montant, String reference) {
}
