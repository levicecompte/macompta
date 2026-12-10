package com.macompta.application.service;

import com.macompta.application.port.in.PlanComptableUseCase;
import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.domain.etat.ConsultationCompte;
import com.macompta.domain.etat.ConsultationCompte.CumulMensuel;
import com.macompta.domain.etat.ConsultationCompte.SoldeExercice;
import com.macompta.domain.etat.ConsultationCompte.SoldesBancaires;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CategorieCompte;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.OptionsCompte;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class PlanComptableService implements PlanComptableUseCase {

    private static final int HISTORIQUE_EXERCICES = 11;

    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final AnalytiqueRepository analytique;
    private final EcritureRepository ecritures;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public PlanComptableService(CompteRepository comptes, JournalRepository journaux, AnalytiqueRepository analytique,
                                EcritureRepository ecritures, DossierRepository dossiers, Clock horloge) {
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.analytique = Objects.requireNonNull(analytique);
        this.ecritures = Objects.requireNonNull(ecritures);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public List<Compte> lister(UUID dossierId) {
        chargeur.dossier(dossierId);
        return comptes.tousParNumero(dossierId);
    }

    @Override
    public Compte consulter(UUID dossierId, String numero) {
        return charger(dossierId, new NumeroCompte(numero));
    }

    @Override
    public Compte ouvrir(UUID dossierId, Fiche fiche) {
        chargeur.dossier(dossierId);
        NumeroCompte numero = new NumeroCompte(fiche.numero());
        if (comptes.existe(dossierId, numero)) {
            throw new CompteDejaExistantException(numero);
        }
        Compte compte = Compte.ouvrir(numero, fiche.libelle());
        compte = compte.modifier(fiche.libelle(),
                fiche.options() == null ? compte.options() : fiche.options(),
                fiche.tiers(), fiche.banque(), fiche.tva());
        verifierReferences(dossierId, compte);
        return comptes.enregistrer(dossierId, compte);
    }

    @Override
    public Compte modifier(UUID dossierId, String numero, Fiche fiche) {
        Compte existant = charger(dossierId, new NumeroCompte(numero));
        if (fiche.numero() != null && !fiche.numero().isBlank()
                && !new NumeroCompte(fiche.numero()).equals(existant.numero())) {
            throw new RegleMetierException("Le numéro d'un compte ne se modifie pas : créez un nouveau compte");
        }
        Compte modifie = existant.modifier(fiche.libelle(),
                fiche.options() == null ? existant.options() : fiche.options(),
                fiche.tiers() == null ? existant.tiers() : fiche.tiers(),
                fiche.banque() == null ? existant.banque() : fiche.banque(),
                fiche.tva() == null ? existant.tva() : fiche.tva());
        verifierReferences(dossierId, modifie);
        comptes.modifier(dossierId, modifie);
        return modifie;
    }

    private void verifierReferences(UUID dossierId, Compte compte) {
        OptionsCompte options = compte.options();
        if (options.compteTvaDefaut() != null) {
            Compte tva = comptes.parNumero(dossierId, options.compteTvaDefaut())
                    .orElseThrow(() -> new RegleMetierException("Compte de TVA par défaut inconnu : " + options.compteTvaDefaut()));
            if (tva.categorie() != CategorieCompte.TVA) {
                throw new RegleMetierException("Le compte de TVA par défaut doit appartenir à la racine 445");
            }
        }
        if (options.contrepartieDefaut() != null && !options.contrepartieDefaut().equals(compte.numero())
                && !comptes.existe(dossierId, options.contrepartieDefaut())) {
            throw new RegleMetierException("Compte de contrepartie par défaut inconnu : " + options.contrepartieDefaut());
        }
        if (options.analytiqueDefaut() != null && !analytique.existe(dossierId, options.analytiqueDefaut())) {
            throw new RegleMetierException("Code analytique par défaut inconnu : " + options.analytiqueDefaut());
        }
        if (compte.tiers() != null && compte.tiers().modePaiement() != null
                && journaux.modes(dossierId).stream().noneMatch(m -> m.code().equals(compte.tiers().modePaiement()))) {
            throw new RegleMetierException("Mode de paiement inconnu : " + compte.tiers().modePaiement());
        }
    }

    @Override
    public void supprimer(UUID dossierId, String numero) {
        Compte compte = charger(dossierId, new NumeroCompte(numero));
        Dossier dossier = chargeur.dossier(dossierId);
        if (comptes.estMouvemente(dossierId, compte.numero())) {
            throw new RegleMetierException("Le compte " + compte.numero() + " est mouvementé : suppression impossible");
        }
        if (compte.numero().equals(dossier.comptabilite().compteAttente())) {
            throw new RegleMetierException("Le compte " + compte.numero() + " est le compte d'attente du dossier");
        }
        journaux.tous(dossierId).stream().filter(j -> compte.numero().equals(j.contrepartie())).findFirst()
                .ifPresent(j -> {
                    throw new RegleMetierException("Le compte " + compte.numero() + " est la contrepartie du journal " + j.code());
                });
        comptes.supprimer(dossierId, compte.numero());
    }

    @Override
    public ConsultationCompte consultation(UUID dossierId, String numero, UUID exerciceId) {
        Compte compte = charger(dossierId, new NumeroCompte(numero));
        Exercice exercice = chargeur.exerciceOuCourant(dossierId, exerciceId, LocalDate.now(horloge));
        CritereLignes surCompte = CritereLignes.toutes().surCompte(compte.numero().valeur());

        List<LigneComptable> lignes = ecritures.lignes(dossierId, surCompte.entre(exercice.debut(), exercice.fin()));
        List<CumulMensuel> cumuls = new ArrayList<>();
        for (YearMonth mois = YearMonth.from(exercice.debut()); !mois.isAfter(YearMonth.from(exercice.fin())); mois = mois.plusMonths(1)) {
            YearMonth m = mois;
            List<LigneComptable> duMois = lignes.stream().filter(l -> YearMonth.from(l.date()).equals(m)).toList();
            cumuls.add(new CumulMensuel(m.toString(),
                    Montants.somme(duMois, LigneComptable::debit), Montants.somme(duMois, LigneComptable::credit),
                    soldeStatut(duMois, StatutEcriture.VALIDEE), soldeStatut(duMois, StatutEcriture.BROUILLARD),
                    soldeStatut(duMois, StatutEcriture.SIMULATION)));
        }

        List<Exercice> anterieurs = chargeur.exercices(dossierId).stream()
                .filter(e -> !e.debut().isAfter(exercice.debut())).toList();
        List<SoldeExercice> soldes = new ArrayList<>();
        for (Exercice e : anterieurs.reversed().stream().limit(HISTORIQUE_EXERCICES).toList()) {
            List<LigneComptable> validees = ecritures.lignes(dossierId, new CritereLignes(e.debut(), e.fin(),
                    java.util.EnumSet.of(StatutEcriture.VALIDEE), null, null, compte.numero().valeur(), null, null, null));
            BigDecimal debit = Montants.somme(validees, LigneComptable::debit);
            BigDecimal credit = Montants.somme(validees, LigneComptable::credit);
            soldes.add(new SoldeExercice(e.libelle(), e.debut(), e.fin(), e.cloture(), debit, credit, debit.subtract(credit)));
        }

        SoldesBancaires bancaires = null;
        if (compte.options().pointable()) {
            List<LigneComptable> toutes = ecritures.lignes(dossierId, surCompte);
            BigDecimal reel = Montants.somme(toutes, LigneComptable::solde);
            BigDecimal pointe = Montants.somme(toutes.stream().filter(LigneComptable::estPointee).toList(), LigneComptable::solde);
            BigDecimal decouvert = compte.banque() == null ? null : compte.banque().decouvertAutorise();
            boolean depasse = reel.signum() < 0 && reel.negate().compareTo(Montants.ouZero(decouvert)) > 0;
            bancaires = new SoldesBancaires(reel, pointe, reel.subtract(pointe), decouvert, depasse);
        }
        return new ConsultationCompte(compte.numero().valeur(), compte.libelle(), cumuls, soldes, bancaires);
    }

    private static BigDecimal soldeStatut(List<LigneComptable> lignes, StatutEcriture statut) {
        return Montants.somme(lignes.stream().filter(l -> l.statut() == statut).toList(), LigneComptable::solde);
    }

    private Compte charger(UUID dossierId, NumeroCompte numero) {
        chargeur.dossier(dossierId);
        return comptes.parNumero(dossierId, numero)
                .orElseThrow(() -> new IntrouvableException("Compte inconnu : " + numero));
    }
}
