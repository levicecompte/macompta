package com.macompta.application.service;

import com.macompta.application.port.in.AnalytiqueUseCase;
import com.macompta.application.port.in.BanqueUseCase;
import com.macompta.application.port.in.DemonstrationUseCase;
import com.macompta.application.port.in.DossiersUseCase;
import com.macompta.application.port.in.LettrageUseCase;
import com.macompta.application.port.in.PlanComptableUseCase;
import com.macompta.application.port.in.SaisieUseCase;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.model.CodeAnalytique;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.ModelePlanComptable;
import com.macompta.domain.model.ParametresComptables;
import com.macompta.domain.model.ParametresTva;
import com.macompta.domain.model.Societe;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class DemonstrationService implements DemonstrationUseCase {

    private final DossiersUseCase dossiers;
    private final PlanComptableUseCase plan;
    private final AnalytiqueUseCase analytique;
    private final SaisieUseCase saisie;
    private final LettrageUseCase lettrage;
    private final BanqueUseCase banque;
    private final Transactions transactions;
    private final Clock horloge;

    public DemonstrationService(DossiersUseCase dossiers, PlanComptableUseCase plan, AnalytiqueUseCase analytique,
                                SaisieUseCase saisie, LettrageUseCase lettrage, BanqueUseCase banque,
                                Transactions transactions, Clock horloge) {
        this.dossiers = Objects.requireNonNull(dossiers);
        this.plan = Objects.requireNonNull(plan);
        this.analytique = Objects.requireNonNull(analytique);
        this.saisie = Objects.requireNonNull(saisie);
        this.lettrage = Objects.requireNonNull(lettrage);
        this.banque = Objects.requireNonNull(banque);
        this.transactions = Objects.requireNonNull(transactions);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public Dossier creer() {
        return transactions.executer(() -> {
            int annee = LocalDate.now(horloge).getYear();
            Societe societe = new Societe("Société Démo SARL", "SARL", new BigDecimal("10000"), "RCS Paris 123 456 789",
                    "12345678901234", "7022Z", "12 rue de la Paix", "75002", "Paris", "01 23 45 67 89", "contact@demo.example",
                    null, null, null);
            Dossier dossier = dossiers.creer(new DossiersUseCase.Creation(societe, ModelePlanComptable.PCG,
                    LocalDate.of(annee, 1, 1), LocalDate.of(annee, 12, 31), ParametresComptables.parDefaut(),
                    ParametresTva.parDefaut(), null, null, true));
            UUID id = dossier.id();

            plan.ouvrir(id, new PlanComptableUseCase.Fiche("411DURAND", "Durand SA"));
            plan.ouvrir(id, new PlanComptableUseCase.Fiche("411MARTIN", "Martin & Fils"));
            plan.ouvrir(id, new PlanComptableUseCase.Fiche("401LEGRAND", "Legrand Fournitures"));
            plan.ouvrir(id, new PlanComptableUseCase.Fiche("401TELECOM", "Télécom Pro"));
            analytique.enregistrer(id, new CodeAnalytique("PROJET1", "Projet Alpha", true));
            analytique.enregistrer(id, new CodeAnalytique("PROJET2", "Projet Beta", true));

            Ecriture capital = ecrire(id, "AN", LocalDate.of(annee, 1, 1), "Capital social", StatutEcriture.VALIDEE,
                    SaisieUseCase.Ligne.debit("512000", new BigDecimal("10000")),
                    SaisieUseCase.Ligne.credit("101000", new BigDecimal("10000")));
            Ecriture venteDurand = vente(id, LocalDate.of(annee, 2, 15), "Facture Durand — mission de conseil", "411DURAND",
                    "1000.00", "PROJET1", StatutEcriture.VALIDEE);
            vente(id, LocalDate.of(annee, 3, 10), "Facture Martin — audit", "411MARTIN", "2000.00", "PROJET2",
                    StatutEcriture.VALIDEE);
            Ecriture achatLegrand = ecrire(id, "AC", LocalDate.of(annee, 2, 5), "Fournitures Legrand", StatutEcriture.VALIDEE,
                    SaisieUseCase.Ligne.debit("607000", new BigDecimal("500.00")),
                    SaisieUseCase.Ligne.debit("445660", new BigDecimal("100.00")),
                    SaisieUseCase.Ligne.credit("401LEGRAND", new BigDecimal("600.00")));
            ecrire(id, "AC", LocalDate.of(annee, 3, 20), "Abonnement télécom", StatutEcriture.VALIDEE,
                    SaisieUseCase.Ligne.debit("626000", new BigDecimal("80.00")),
                    SaisieUseCase.Ligne.debit("445660", new BigDecimal("16.00")),
                    SaisieUseCase.Ligne.credit("401TELECOM", new BigDecimal("96.00")));
            Ecriture reglementDurand = ecrire(id, "BQ", LocalDate.of(annee, 3, 20), "Règlement Durand", StatutEcriture.VALIDEE,
                    SaisieUseCase.Ligne.debit("512000", new BigDecimal("1200.00")),
                    SaisieUseCase.Ligne.credit("411DURAND", new BigDecimal("1200.00")));
            Ecriture reglementLegrand = ecrire(id, "BQ", LocalDate.of(annee, 4, 10), "Règlement Legrand", StatutEcriture.VALIDEE,
                    SaisieUseCase.Ligne.debit("401LEGRAND", new BigDecimal("600.00")),
                    SaisieUseCase.Ligne.credit("512000", new BigDecimal("600.00")));
            vente(id, LocalDate.of(annee, 5, 12), "Facture Martin — formation (à valider)", "411MARTIN", "500.00", "PROJET2",
                    StatutEcriture.BROUILLARD);

            lettrage.lettrer(id, new LettrageUseCase.Lettrage("411DURAND",
                    List.of(ligne(venteDurand, "411DURAND"), ligne(reglementDurand, "411DURAND")), null, null));
            lettrage.lettrer(id, new LettrageUseCase.Lettrage("401LEGRAND",
                    List.of(ligne(achatLegrand, "401LEGRAND"), ligne(reglementLegrand, "401LEGRAND")), null, null));
            banque.pointer(id, "512000", List.of(ligne(capital, "512000")), LocalDate.of(annee, 1, 2));
            banque.pointer(id, "512000", List.of(ligne(reglementDurand, "512000"), ligne(reglementLegrand, "512000")),
                    LocalDate.of(annee, 4, 30));
            return dossiers.consulter(id);
        });
    }

    /** Facture de vente avec TVA à 20 % : tiers au débit, 706000 et 445710 au crédit. */
    private Ecriture vente(UUID id, LocalDate date, String libelle, String client, String ht, String analytiqueCode,
                           StatutEcriture statut) {
        BigDecimal montantHt = new BigDecimal(ht);
        BigDecimal tva = montantHt.multiply(new BigDecimal("0.20")).setScale(2, java.math.RoundingMode.HALF_UP);
        return ecrire(id, "VE", date, libelle, statut,
                SaisieUseCase.Ligne.debit(client, montantHt.add(tva)),
                new SaisieUseCase.Ligne("706000", null, null, montantHt, null, null, null, analytiqueCode, null),
                SaisieUseCase.Ligne.credit("445710", tva));
    }

    private Ecriture ecrire(UUID id, String journal, LocalDate date, String libelle, StatutEcriture statut,
                            SaisieUseCase.Ligne... lignes) {
        return saisie.saisir(id, new SaisieUseCase.Saisie(journal, date, null, libelle, statut, List.of(lignes), false, false));
    }

    private static UUID ligne(Ecriture ecriture, String compte) {
        return ecriture.lignes().stream().filter(l -> l.compte().valeur().equals(compte)).map(LigneEcriture::id)
                .findFirst().orElseThrow();
    }
}
