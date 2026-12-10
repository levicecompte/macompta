package com.macompta.application.service;

import com.macompta.application.echange.ConfigurationCsv;
import com.macompta.application.echange.FormatReleve;
import com.macompta.application.echange.LecteurReleve;
import com.macompta.application.echange.OperationReleve;
import com.macompta.application.port.in.BanqueUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.etat.EtatPointage;
import com.macompta.domain.etat.Rapprochement;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class BanqueService implements BanqueUseCase {

    /** Écart de dates toléré entre le relevé et l'écriture pour proposer un pointage. */
    private static final long TOLERANCE_JOURS = 15;
    /** Le pointage et le rapprochement ignorent les simulations. */
    private static final Set<StatutEcriture> REELLES = EnumSet.of(StatutEcriture.BROUILLARD, StatutEcriture.VALIDEE);

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;

    public BanqueService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                         DossierRepository dossiers, Transactions transactions) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
    }

    @Override
    public EtatPointage pointage(UUID dossierId, String compte, LocalDate du, LocalDate au, boolean nonPointeesSeulement) {
        Compte banque = pointable(dossierId, compte);
        List<LigneComptable> toutes = ecritures.lignes(dossierId, surCompte(banque));
        BigDecimal reel = Montants.somme(toutes, LigneComptable::solde);
        BigDecimal pointe = Montants.somme(toutes.stream().filter(LigneComptable::estPointee).toList(), LigneComptable::solde);
        List<LigneComptable> affichees = toutes.stream()
                .filter(l -> du == null || !l.date().isBefore(du))
                .filter(l -> au == null || !l.date().isAfter(au))
                .filter(l -> !nonPointeesSeulement || !l.estPointee())
                .toList();
        return new EtatPointage(banque.numero().valeur(), banque.libelle(), affichees, reel, pointe, reel.subtract(pointe));
    }

    @Override
    public void pointer(UUID dossierId, String compte, List<UUID> lignes, LocalDate dateReleve) {
        Compte banque = pointable(dossierId, compte);
        if (dateReleve == null) {
            throw new RegleMetierException("La date du relevé est obligatoire pour pointer");
        }
        ecritures.pointer(dossierId, verifierLignes(dossierId, banque, lignes), dateReleve);
    }

    @Override
    public void depointer(UUID dossierId, String compte, List<UUID> lignes) {
        Compte banque = pointable(dossierId, compte);
        ecritures.pointer(dossierId, verifierLignes(dossierId, banque, lignes), null);
    }

    private List<UUID> verifierLignes(UUID dossierId, Compte banque, List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new RegleMetierException("Sélectionnez au moins une ligne");
        }
        List<LigneComptable> lignes = ecritures.lignesParId(dossierId, ids);
        var exercices = chargeur.exercices(dossierId);
        for (LigneComptable l : lignes) {
            if (!l.compte().equals(banque.numero().valeur())) {
                throw new RegleMetierException("La ligne « " + l.libelleAffiche() + " » ne porte pas sur le compte " + banque.numero());
            }
            exercices.stream().filter(e -> e.contient(l.date()) && e.cloture()).findFirst().ifPresent(e -> {
                throw new RegleMetierException("La ligne du " + Dates.fr(l.date()) + " appartient à un exercice clôturé");
            });
        }
        return lignes.stream().map(LigneComptable::ligneId).toList();
    }

    @Override
    public Rapprochement rapprochement(UUID dossierId, String compte, LocalDate dateReleve, BigDecimal soldeReleve) {
        Compte banque = pointable(dossierId, compte);
        if (dateReleve == null || soldeReleve == null) {
            throw new RegleMetierException("Date et solde du relevé obligatoires");
        }
        List<LigneComptable> jusquA = ecritures.lignes(dossierId, surCompte(banque).entre(null, dateReleve));
        BigDecimal soldeComptable = Montants.somme(jusquA, LigneComptable::solde);
        List<LigneComptable> nonPointees = jusquA.stream()
                .filter(l -> l.pointage() == null || l.pointage().isAfter(dateReleve))
                .toList();
        BigDecimal debit = Montants.somme(nonPointees, LigneComptable::debit);
        BigDecimal credit = Montants.somme(nonPointees, LigneComptable::credit);
        BigDecimal theorique = soldeComptable.subtract(debit).add(credit);
        BigDecimal releve = Montants.arrondi(soldeReleve);
        return new Rapprochement(banque.numero().valeur(), dateReleve, releve, soldeComptable, nonPointees, debit, credit,
                theorique, releve.subtract(theorique));
    }

    @Override
    public AnalyseReleve analyserReleve(UUID dossierId, String compte, String contenu, FormatReleve format, ConfigurationCsv csv) {
        Compte banque = pointable(dossierId, compte);
        List<OperationReleve> operations = LecteurReleve.lire(contenu, format, csv);
        List<LigneComptable> candidates = new ArrayList<>(ecritures.lignes(dossierId, surCompte(banque).nonPointees()));
        Set<UUID> deja = new HashSet<>();
        List<Proposition> propositions = new ArrayList<>();
        int rapprochees = 0;
        for (OperationReleve op : operations) {
            LigneComptable trouvee = candidates.stream()
                    .filter(l -> !deja.contains(l.ligneId()))
                    .filter(l -> l.solde().compareTo(op.montant()) == 0)
                    .filter(l -> Math.abs(ChronoUnit.DAYS.between(l.date(), op.date())) <= TOLERANCE_JOURS)
                    .min(Comparator.comparingLong(l -> Math.abs(ChronoUnit.DAYS.between(l.date(), op.date()))))
                    .orElse(null);
            if (trouvee != null) {
                deja.add(trouvee.ligneId());
                rapprochees++;
                propositions.add(new Proposition(op, trouvee.ligneId(), trouvee.libelleAffiche(), trouvee.date()));
            } else {
                propositions.add(new Proposition(op, null, null, null));
            }
        }
        return new AnalyseReleve(banque.numero().valeur(), propositions, rapprochees, operations.size() - rapprochees);
    }

    @Override
    public ResultatReleve integrerReleve(UUID dossierId, String compte, Integration integration) {
        return transactions.executer(() -> {
            Compte banque = pointable(dossierId, compte);
            if (integration.dateReleve() == null) {
                throw new RegleMetierException("La date du relevé est obligatoire");
            }
            int pointees = 0;
            if (integration.lignesAPointer() != null && !integration.lignesAPointer().isEmpty()) {
                List<UUID> ids = verifierLignes(dossierId, banque, integration.lignesAPointer());
                ecritures.pointer(dossierId, ids, integration.dateReleve());
                pointees = ids.size();
            }
            int creees = 0;
            List<Creation> creations = integration.creations() == null ? List.of() : integration.creations();
            if (!creations.isEmpty()) {
                Journal journal = journalDeBanque(dossierId, banque);
                for (Creation c : creations) {
                    ecritures.enregistrer(dossierId, ecritureDeReleve(dossierId, banque, journal, c, integration));
                    creees++;
                }
            }
            return new ResultatReleve(pointees + creees, creees);
        });
    }

    private Ecriture ecritureDeReleve(UUID dossierId, Compte banque, Journal journal, Creation c, Integration integration) {
        if (c.montant() == null || c.montant().signum() == 0) {
            throw new RegleMetierException("Opération « " + c.libelle() + " » : montant nul");
        }
        if (c.contrepartie() == null || c.contrepartie().isBlank()) {
            throw new RegleMetierException("Opération « " + c.libelle() + " » : compte de contrepartie obligatoire");
        }
        NumeroCompte contrepartie = new NumeroCompte(c.contrepartie());
        if (!comptes.existe(dossierId, contrepartie)) {
            throw new RegleMetierException("Compte de contrepartie inconnu : " + contrepartie);
        }
        LocalDate date = c.date() == null ? integration.dateReleve() : c.date();
        chargeur.exigerPeriodeOuverte(dossierId, date);
        BigDecimal montant = c.montant().abs();
        boolean encaissement = c.montant().signum() > 0;
        LigneEcriture surBanque = new LigneEcriture(null, banque.numero(), null,
                encaissement ? montant : BigDecimal.ZERO, encaissement ? BigDecimal.ZERO : montant,
                null, c.modePaiement(), null, null, null, null, integration.dateReleve());
        LigneEcriture surContrepartie = encaissement ? LigneEcriture.credit(contrepartie, montant) : LigneEcriture.debit(contrepartie, montant);
        String libelle = c.libelle() == null || c.libelle().isBlank() ? "Opération bancaire" : c.libelle();
        return Ecriture.saisir(journal.code(), date, null, libelle,
                integration.statut() == null ? StatutEcriture.BROUILLARD : integration.statut(),
                List.of(surBanque, surContrepartie));
    }

    /** Un relevé ne se saisit que sur le journal de banque du compte (RG-12). */
    private Journal journalDeBanque(UUID dossierId, Compte banque) {
        return journaux.tous(dossierId).stream()
                .filter(j -> j.type().estTresorerie() && banque.numero().equals(j.contrepartie()))
                .findFirst()
                .orElseThrow(() -> new RegleMetierException("Aucun journal de banque n'a pour contrepartie le compte "
                        + banque.numero() + " : créez-le dans les journaux"));
    }

    private static CritereLignes surCompte(Compte banque) {
        return new CritereLignes(null, null, REELLES, null, null, banque.numero().valeur(), null, null, null);
    }

    private Compte pointable(UUID dossierId, String numero) {
        chargeur.dossier(dossierId);
        NumeroCompte n = new NumeroCompte(numero);
        Compte compte = comptes.parNumero(dossierId, n).orElseThrow(() -> new IntrouvableException("Compte inconnu : " + n));
        if (!compte.options().pointable()) {
            throw new RegleMetierException("Le compte " + n + " n'est pas pointable (option du compte)");
        }
        return compte;
    }
}
