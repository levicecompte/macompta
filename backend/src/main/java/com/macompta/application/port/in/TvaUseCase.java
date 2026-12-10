package com.macompta.application.port.in;

import com.macompta.domain.model.DeclarationTva;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : déclarations de TVA et écritures associées (module 3.10, TVA-01 à TVA-04). */
public interface TvaUseCase {

    /** État préparatoire de la période, sans rien enregistrer (TVA-01). */
    EtatTva etat(UUID dossierId, DeclarationTva.Type type, LocalDate du, LocalDate au, boolean inclureBrouillard);

    /** Enregistre l'état préparatoire de la période comme déclaration (TVA-02). */
    DeclarationTva declarer(UUID dossierId, DeclarationTva.Type type, LocalDate du, LocalDate au);

    List<DeclarationTva> declarations(UUID dossierId);

    /** Refusé si l'écriture de liquidation a été générée : contrepassez-la d'abord. */
    void supprimer(UUID dossierId, UUID declarationId);

    /** Écriture de liquidation : solde les comptes de TVA vers la TVA à décaisser ou le crédit à reporter (TVA-03). */
    Ecriture liquider(UUID dossierId, UUID declarationId, Operation operation);

    /** Règlement de la TVA à décaisser par la banque (TVA-04). */
    Ecriture payer(UUID dossierId, UUID declarationId, Reglement reglement);

    /** Acompte de TVA du régime simplifié, réglé par la banque (TVA-04). */
    DeclarationTva verserAcompte(UUID dossierId, Acompte acompte);

    /** Demande de remboursement d'un crédit de TVA : virement du crédit à reporter (TVA-04). */
    Ecriture demanderRemboursement(UUID dossierId, Remboursement remboursement);

    /** Encaissement du remboursement demandé (TVA-04). */
    Ecriture encaisserRemboursement(UUID dossierId, Reglement reglement);

    record LigneTva(String compte, String libelle, BigDecimal taux, BigDecimal base, BigDecimal tva) {
    }

    record EtatTva(DeclarationTva.Type type, LocalDate debut, LocalDate fin, List<LigneTva> collectee,
                   List<LigneTva> deductible, BigDecimal totalCollectee, BigDecimal totalDeductible,
                   BigDecimal creditAnterieur, BigDecimal acomptes, BigDecimal tvaDue, BigDecimal creditAReporter) {
    }

    /** Date, journal et statut de l'écriture générée ; valeurs par défaut : fin de période, OD, brouillard. */
    record Operation(LocalDate date, String journal, StatutEcriture statut) {
    }

    /** Règlement ou encaissement : montant imposé par la déclaration, sauf règlement de remboursement. */
    record Reglement(LocalDate date, String banque, String journal, BigDecimal montant, StatutEcriture statut) {
    }

    record Acompte(LocalDate date, BigDecimal montant, String banque, String journal, StatutEcriture statut) {
    }

    record Remboursement(LocalDate date, BigDecimal montant, String journal, StatutEcriture statut) {
    }
}
