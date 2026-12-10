package com.macompta.application.service;

import com.macompta.application.port.in.ClotureUseCase;
import com.macompta.application.port.in.Fichier;
import com.macompta.application.port.in.SaisieUseCase;
import com.macompta.application.port.out.ArchiveRepository;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.ArchiveLegale;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.OptionsCompte;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

public class ClotureService implements ClotureUseCase {

    private static final String LIBELLE_SOLDE_POINTE = "Solde pointé reporté";
    private static final String COMPTE_BENEFICE = "120000";
    private static final String COMPTE_PERTE = "129000";

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final DossierRepository dossiers;
    private final ArchiveRepository archives;
    private final SaisieUseCase saisie;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public ClotureService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                          DossierRepository dossiers, ArchiveRepository archives, SaisieUseCase saisie,
                          Transactions transactions, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.dossiers = Objects.requireNonNull(dossiers);
        this.archives = Objects.requireNonNull(archives);
        this.saisie = Objects.requireNonNull(saisie);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    private List<LigneComptable> validees(UUID dossierId, Exercice exercice) {
        return ecritures.lignes(dossierId, CritereLignes.periode(exercice.debut(), exercice.fin(), EnumSet.of(StatutEcriture.VALIDEE)));
    }

    // --- CLO-01 : contrôle -------------------------------------------------------------------------

    @Override
    public ControleCloture controler(UUID dossierId, UUID exerciceId) {
        chargeur.dossier(dossierId);
        Exercice exercice = chargeur.exercice(dossierId, exerciceId);
        List<Point> points = new ArrayList<>();
        if (exercice.cloture()) {
            points.add(new Point(Niveau.BLOQUANT, "L'exercice " + exercice.libelle() + " est déjà clôturé"));
        }
        for (Exercice e : chargeur.exercices(dossierId)) {
            if (e.fin().isBefore(exercice.debut()) && !e.cloture()) {
                points.add(new Point(Niveau.BLOQUANT, "Clôturez d'abord l'exercice " + e.libelle()));
            }
        }
        int brouillard = ecritures.rechercher(dossierId, new EcritureRepository.Filtre(
                exercice.debut(), exercice.fin(), null, StatutEcriture.BROUILLARD, null, null, 0)).size();
        int simulations = ecritures.rechercher(dossierId, new EcritureRepository.Filtre(
                exercice.debut(), exercice.fin(), null, StatutEcriture.SIMULATION, null, null, 0)).size();
        if (brouillard > 0) {
            points.add(new Point(Niveau.BLOQUANT, brouillard + " écriture(s) en brouillard : validez-les ou supprimez-les"));
        }
        if (simulations > 0) {
            points.add(new Point(Niveau.BLOQUANT, simulations + " écriture(s) en simulation : validez-les ou supprimez-les"));
        }
        Exercice suivant = suivantExistant(dossierId, exercice);
        if (suivant != null && !ecritures.rechercher(dossierId, new EcritureRepository.Filtre(
                suivant.debut(), suivant.fin(), Journal.A_NOUVEAUX, null, null, null, 1)).isEmpty()) {
            points.add(new Point(Niveau.BLOQUANT, "L'exercice suivant contient déjà des à-nouveaux : supprimez-les avant la clôture"));
        }
        if (journaux.parCode(dossierId, Journal.A_NOUVEAUX).isEmpty()) {
            points.add(new Point(Niveau.BLOQUANT, "Le journal des à-nouveaux (AN) n'existe pas"));
        }

        List<LigneComptable> lignes = validees(dossierId, exercice);
        BigDecimal debit = Montants.somme(lignes, LigneComptable::debit);
        BigDecimal credit = Montants.somme(lignes, LigneComptable::credit);
        if (debit.compareTo(credit) != 0) {
            points.add(new Point(Niveau.BLOQUANT, "La balance n'est pas équilibrée (écart de "
                    + debit.subtract(credit).toPlainString() + ")"));
        }
        if (lignes.isEmpty()) {
            points.add(new Point(Niveau.INFORMATION, "Aucune écriture validée dans l'exercice"));
        }
        BigDecimal resultat = resultat(lignes);

        Map<String, Compte> plan = plan(dossierId);
        long tiersNonLettres = lignes.stream().filter(l -> options(plan, l.compte()).lettrable() && l.lettrage() == null).count();
        long banqueNonPointees = lignes.stream().filter(l -> options(plan, l.compte()).pointable() && l.pointage() == null).count();
        if (tiersNonLettres > 0) {
            points.add(new Point(Niveau.INFORMATION, tiersNonLettres + " ligne(s) de tiers non lettrées, reportées une à une"
                    + " dans l'exercice suivant"));
        }
        if (banqueNonPointees > 0) {
            points.add(new Point(Niveau.INFORMATION, banqueNonPointees + " ligne(s) de banque non pointées, reportées une à une"
                    + " dans l'exercice suivant"));
        }
        BigDecimal attente = soldeRacine(lignes, "471");
        if (attente.signum() != 0) {
            points.add(new Point(Niveau.AVERTISSEMENT, "Le compte d'attente 471 présente un solde de "
                    + attente.toPlainString() + " : imputez-le avant de clôturer"));
        }
        BigDecimal resultatAnterieur = soldeRacine(lignes, "120").add(soldeRacine(lignes, "129"));
        if (resultatAnterieur.signum() != 0) {
            points.add(new Point(Niveau.AVERTISSEMENT, "Le résultat de l'exercice précédent (compte 12) n'est pas affecté :"
                    + " il sera cumulé au résultat de cet exercice"));
        }
        points.add(new Point(Niveau.INFORMATION, "Résultat de l'exercice : "
                + (resultat.signum() >= 0 ? "bénéfice de " : "perte de ") + resultat.abs().toPlainString()));
        points.add(new Point(Niveau.INFORMATION, suivant == null
                ? "L'exercice suivant sera créé (" + Dates.fr(exercice.suivant().debut()) + " au " + Dates.fr(exercice.suivant().fin()) + ")"
                : "L'exercice suivant existe déjà (" + suivant.libelle() + ")"));
        boolean cloturable = points.stream().noneMatch(p -> p.niveau() == Niveau.BLOQUANT);
        return new ControleCloture(exercice.id(), exercice.libelle(), points, cloturable, resultat);
    }

    private static BigDecimal resultat(List<LigneComptable> lignes) {
        return lignes.stream().filter(l -> l.compte().startsWith("7") || l.compte().startsWith("6"))
                .map(l -> l.credit().subtract(l.debit())).reduce(Montants.ZERO, BigDecimal::add);
    }

    private static BigDecimal soldeRacine(List<LigneComptable> lignes, String racine) {
        return lignes.stream().filter(l -> l.compte().startsWith(racine)).map(LigneComptable::solde)
                .reduce(Montants.ZERO, BigDecimal::add);
    }

    private static OptionsCompte options(Map<String, Compte> plan, String numero) {
        return plan.get(numero).options();
    }

    private Map<String, Compte> plan(UUID dossierId) {
        return comptes.tousParNumero(dossierId).stream().collect(Collectors.toMap(c -> c.numero().valeur(), c -> c));
    }

    private Exercice suivantExistant(UUID dossierId, Exercice exercice) {
        return chargeur.exercices(dossierId).stream().filter(e -> e.debut().equals(exercice.fin().plusDays(1))).findFirst().orElse(null);
    }

    // --- CLO-02 : clôture ----------------------------------------------------------------------------

    @Override
    public ResultatCloture cloturer(UUID dossierId, UUID exerciceId) {
        return transactions.executer(() -> {
            ControleCloture controle = controler(dossierId, exerciceId);
            if (!controle.cloturable()) {
                throw new RegleMetierException("Clôture impossible : " + controle.points().stream()
                        .filter(p -> p.niveau() == Niveau.BLOQUANT).map(Point::message).collect(Collectors.joining(" ; ")));
            }
            Dossier dossier = chargeur.dossier(dossierId);
            Exercice exercice = chargeur.exercice(dossierId, exerciceId);
            Exercice suivant = suivantExistant(dossierId, exercice);
            if (suivant == null) {
                suivant = exercice.suivant();
                dossiers.enregistrerExercice(dossierId, suivant);
            }

            List<LigneComptable> lignes = validees(dossierId, exercice);
            Map<String, Compte> plan = plan(dossierId);
            List<SaisieUseCase.Ligne> report = new ArrayList<>();
            reporterSoldes(lignes, plan, report);
            ajouterResultat(dossierId, lignes, controle.resultat(), report);

            UUID ecritureReport = null;
            if (report.size() >= 2) {
                Ecriture an = saisie.saisir(dossierId, new SaisieUseCase.Saisie(Journal.A_NOUVEAUX, suivant.debut(), null,
                        "À-nouveaux de l'exercice " + exercice.libelle(), StatutEcriture.VALIDEE, report, false, false));
                ecritureReport = an.id();
                List<UUID> pointees = an.lignes().stream().filter(l -> LIBELLE_SOLDE_POINTE.equals(l.libelle())).map(LigneEcriture::id).toList();
                if (!pointees.isEmpty()) {
                    ecritures.pointer(dossierId, pointees, exercice.fin());
                }
            }

            Exercice cloture = exercice.cloturer();
            dossiers.enregistrerExercice(dossierId, cloture);

            FichierFec fec = FichierFec.generer(ecritures, journaux, dossier, exercice);
            ArchiveLegale archive = new ArchiveLegale(UUID.randomUUID(), exercice.id(), fec.nom(), fec.empreinte(),
                    fec.contenu().length, horloge.instant());
            archives.enregistrer(dossierId, archive, fec.contenu());
            return new ResultatCloture(cloture, suivant, controle.resultat(), ecritureReport, report.size(), archive);
        });
    }

    /**
     * Soldes des comptes de bilan : une ligne par compte, sauf les comptes lettrables (lignes non
     * lettrées une à une) et pointables (lignes non pointées une à une et solde pointé global).
     */
    private static void reporterSoldes(List<LigneComptable> lignes, Map<String, Compte> plan, List<SaisieUseCase.Ligne> report) {
        Map<String, List<LigneComptable>> parCompte = lignes.stream()
                .filter(l -> l.compte().charAt(0) >= '1' && l.compte().charAt(0) <= '5')
                .filter(l -> !l.compte().startsWith("120") && !l.compte().startsWith("129"))
                .collect(Collectors.groupingBy(LigneComptable::compte, TreeMap::new, Collectors.toList()));
        for (Map.Entry<String, List<LigneComptable>> entree : parCompte.entrySet()) {
            OptionsCompte options = plan.get(entree.getKey()).options();
            List<LigneComptable> ls = entree.getValue();
            if (options.lettrable()) {
                ls.stream().filter(l -> l.lettrage() == null).forEach(l -> report.add(detail(l, options)));
            } else if (options.pointable()) {
                BigDecimal pointe = ls.stream().filter(l -> l.pointage() != null).map(LigneComptable::solde)
                        .reduce(Montants.ZERO, BigDecimal::add);
                if (pointe.signum() != 0) {
                    report.add(solde(entree.getKey(), LIBELLE_SOLDE_POINTE, pointe));
                }
                ls.stream().filter(l -> l.pointage() == null).forEach(l -> report.add(detail(l, options)));
            } else {
                BigDecimal solde = ls.stream().map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
                if (solde.signum() != 0) {
                    report.add(solde(entree.getKey(), "Report à nouveau", solde));
                }
            }
        }
    }

    private static SaisieUseCase.Ligne solde(String compte, String libelle, BigDecimal solde) {
        return solde.signum() > 0
                ? new SaisieUseCase.Ligne(compte, libelle, solde, null, null, null, null, null, null)
                : new SaisieUseCase.Ligne(compte, libelle, null, solde.negate(), null, null, null, null, null);
    }

    private static SaisieUseCase.Ligne detail(LigneComptable l, OptionsCompte options) {
        String libelle = l.libelleAffiche();
        if (libelle != null && libelle.length() > 255) {
            libelle = libelle.substring(0, 255);
        }
        return new SaisieUseCase.Ligne(l.compte(), libelle, l.debit().signum() > 0 ? l.debit() : null,
                l.credit().signum() > 0 ? l.credit() : null, options.echeance() ? l.echeance() : null, l.modePaiement(),
                l.reference(), null, options.quantite() ? l.quantite() : null);
    }

    /** Résultat de l'exercice, cumulé au solde du compte 12 non affecté, porté au crédit de 120000 ou au débit de 129000. */
    private void ajouterResultat(UUID dossierId, List<LigneComptable> lignes, BigDecimal resultat, List<SaisieUseCase.Ligne> report) {
        BigDecimal total = resultat.subtract(soldeRacine(lignes, "120")).subtract(soldeRacine(lignes, "129"));
        if (total.signum() == 0) {
            return;
        }
        String numero = total.signum() > 0 ? COMPTE_BENEFICE : COMPTE_PERTE;
        if (!comptes.existe(dossierId, new NumeroCompte(numero))) {
            comptes.enregistrer(dossierId, Compte.ouvrir(new NumeroCompte(numero),
                    total.signum() > 0 ? "Résultat de l'exercice (bénéfice)" : "Résultat de l'exercice (perte)"));
        }
        report.add(total.signum() > 0
                ? new SaisieUseCase.Ligne(numero, "Résultat de l'exercice", null, total, null, null, null, null, null)
                : new SaisieUseCase.Ligne(numero, "Résultat de l'exercice", total.negate(), null, null, null, null, null, null));
    }

    // --- LEG : archives ---------------------------------------------------------------------------------

    @Override
    public List<ArchiveLegale> archives(UUID dossierId) {
        chargeur.dossier(dossierId);
        return archives.toutes(dossierId);
    }

    @Override
    public Fichier telecharger(UUID dossierId, UUID archiveId) {
        chargeur.dossier(dossierId);
        ArchiveLegale archive = archive(dossierId, archiveId);
        byte[] contenu = archives.contenu(dossierId, archiveId)
                .orElseThrow(() -> new IntrouvableException("Contenu d'archive introuvable : " + archiveId));
        return new Fichier(archive.nom(), "text/plain;charset=UTF-8", contenu);
    }

    @Override
    public VerificationArchive verifier(UUID dossierId, UUID archiveId) {
        Dossier dossier = chargeur.dossier(dossierId);
        ArchiveLegale archive = archive(dossierId, archiveId);
        byte[] contenu = archives.contenu(dossierId, archiveId)
                .orElseThrow(() -> new IntrouvableException("Contenu d'archive introuvable : " + archiveId));
        String empreinteFichier = FichierFec.sha256(contenu);
        Exercice exercice = chargeur.exercice(dossierId, archive.exerciceId());
        String regeneree = FichierFec.generer(ecritures, journaux, dossier, exercice).empreinte();
        return new VerificationArchive(archiveId, archive.empreinte(), empreinteFichier,
                empreinteFichier.equals(archive.empreinte()), regeneree, regeneree.equals(archive.empreinte()));
    }

    private ArchiveLegale archive(UUID dossierId, UUID archiveId) {
        return archives.parId(dossierId, archiveId).orElseThrow(() -> new IntrouvableException("Archive inconnue : " + archiveId));
    }
}
