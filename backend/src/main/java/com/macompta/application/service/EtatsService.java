package com.macompta.application.service;

import com.macompta.application.port.in.EtatsUseCase;
import com.macompta.application.port.out.BalanceReader;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.domain.etat.Etat;
import com.macompta.domain.model.Balance;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.FicheTva;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneBalance;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.StatutEcriture;
import com.macompta.domain.model.TypeTva;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Éditions de base (ETA-01 à ETA-08) : grand livre, balance, journaux, centralisateur, brouillard
 * et TVA. Les états de tiers et les états financiers sont délégués à des classes dédiées.
 */
public class EtatsService implements EtatsUseCase {

    private final EcritureRepository ecritures;
    private final BalanceReader balances;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final ChargeurDossier chargeur;
    private final Clock horloge;
    private final EtatsTiers tiers;
    private final EtatsFinanciers financiers;

    public EtatsService(EcritureRepository ecritures, BalanceReader balances, CompteRepository comptes,
                        JournalRepository journaux, DossierRepository dossiers, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.balances = Objects.requireNonNull(balances);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
        this.tiers = new EtatsTiers(ecritures, comptes);
        this.financiers = new EtatsFinanciers(ecritures, balances);
    }

    @Override
    public Etat produire(UUID dossierId, TypeEtat type, Critere critere) {
        Critere c = critere == null ? Critere.exercice(null) : critere;
        Set<StatutEcriture> statuts = type == TypeEtat.BROUILLARD
                ? brouillard(c) : CritereLignes.statuts(c.brouillard(), c.simulation());
        ContexteEtat x = contexte(dossierId, c, statuts);
        return switch (type) {
            case GRAND_LIVRE -> grandLivre(x);
            case BALANCE -> balance(x);
            case JOURNAL -> journal(x, "journal", "Journaux", false);
            case BROUILLARD -> journal(x, "brouillard", "Brouillard de saisie", true);
            case CENTRALISATEUR -> centralisateur(x);
            case TVA -> tva(x);
            case ECHEANCIER -> tiers.echeancier(x);
            case BALANCE_AGEE -> tiers.balanceAgee(x);
            case ENCOURS -> tiers.encours(x);
            case PENALITES -> tiers.penalites(x);
            case BILAN -> financiers.bilan(x);
            case RESULTAT -> financiers.compteDeResultat(x);
            case SIG -> financiers.soldesIntermediaires(x);
            case STATISTIQUES -> financiers.statistiques(x);
        };
    }

    @Override
    public List<Relance> relances(UUID dossierId, Critere critere, int niveau) {
        Critere c = critere == null ? Critere.exercice(null) : critere;
        return tiers.relances(contexte(dossierId, c, CritereLignes.statuts(c.brouillard(), c.simulation())), niveau);
    }

    private static Set<StatutEcriture> brouillard(Critere c) {
        Set<StatutEcriture> statuts = EnumSet.of(StatutEcriture.BROUILLARD);
        if (c.simulation()) {
            statuts.add(StatutEcriture.SIMULATION);
        }
        return statuts;
    }

    private ContexteEtat contexte(UUID dossierId, Critere critere, Set<StatutEcriture> statuts) {
        Dossier dossier = chargeur.dossier(dossierId);
        LocalDate aujourdhui = LocalDate.now(horloge);
        Exercice exercice = chargeur.exerciceOuCourant(dossierId, critere.exerciceId(), aujourdhui);
        return ContexteEtat.resoudre(dossier, exercice, aujourdhui, critere, statuts);
    }

    // --- ETA-03 : grand livre -------------------------------------------------------------

    private Etat grandLivre(ContexteEtat x) {
        LocalDate debutLecture = x.exercice().contient(x.du()) ? x.exercice().debut() : x.du();
        List<LigneComptable> lignes = ecritures.lignes(x.dossier().id(), x.lignes(debutLecture, x.au()));
        Map<String, List<LigneComptable>> parCompte = lignes.stream()
                .collect(Collectors.groupingBy(LigneComptable::compte, TreeMap::new, Collectors.toList()));

        Tableau t = new Tableau("grand-livre", "Grand livre")
                .date("date", "Date").texte("journal", "Jnl").entier("mouvement", "Mvt").texte("piece", "Pièce")
                .texte("libelle", "Libellé").texte("lettrage", "Let.")
                .montant("debit", "Débit").montant("credit", "Crédit").montant("solde", "Solde");
        BigDecimal totalDebit = Montants.ZERO;
        BigDecimal totalCredit = Montants.ZERO;
        for (Map.Entry<String, List<LigneComptable>> entree : parCompte.entrySet()) {
            List<LigneComptable> ligneCompte = entree.getValue();
            BigDecimal report = ligneCompte.stream().filter(l -> l.date().isBefore(x.du()))
                    .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
            List<LigneComptable> periode = ligneCompte.stream().filter(l -> !l.date().isBefore(x.du())).toList();
            if (periode.isEmpty() && report.signum() == 0) {
                continue;
            }
            t.titre(entree.getKey() + " — " + ligneCompte.getFirst().libelleCompte());
            BigDecimal courant = report;
            if (report.signum() != 0) {
                t.ligne(null, null, null, null, "Report à nouveau", null, Tableau.debiteur(report), Tableau.crediteur(report), report);
            }
            for (LigneComptable l : periode) {
                courant = courant.add(l.solde());
                t.ligne(l.date(), l.journal(), l.numeroMouvement() == null ? null : l.numeroMouvement().intValue(),
                        l.piece(), l.libelleAffiche(), l.lettrage(), l.debit(), l.credit(), courant);
            }
            BigDecimal debit = Montants.somme(periode, LigneComptable::debit);
            BigDecimal credit = Montants.somme(periode, LigneComptable::credit);
            t.sousTotal(null, null, null, null, "Total du compte " + entree.getKey(), null, debit, credit, courant);
            totalDebit = totalDebit.add(debit);
            totalCredit = totalCredit.add(credit);
        }
        t.total(null, null, null, null, "Total général", null, totalDebit, totalCredit, totalDebit.subtract(totalCredit));
        if (x.du().isAfter(x.exercice().debut()) && x.exercice().contient(x.du())) {
            t.note("Le report à nouveau cumule les mouvements de l'exercice antérieurs au " + Dates.fr(x.du()) + ".");
        }
        return t.construire(x.societe(), x.periode());
    }

    // --- ETA-04 : balance -----------------------------------------------------------------

    private Etat balance(ContexteEtat x) {
        UUID id = x.dossier().id();
        Balance courante = balances.calculer(id, x.lignes());
        Map<String, BigDecimal> precedents = new HashMap<>();
        Map<String, String> libellesPrecedents = new HashMap<>();
        if (x.critere().comparatif()) {
            Balance precedente = balances.calculer(id, x.lignes(x.du().minusYears(1), x.au().minusYears(1)));
            for (LigneBalance l : precedente.lignes()) {
                precedents.put(l.compte().valeur(), l.solde());
                libellesPrecedents.put(l.compte().valeur(), l.libelle());
            }
        }
        Tableau t = new Tableau("balance", "Balance générale")
                .texte("compte", "Compte").texte("libelle", "Libellé")
                .montant("debit", "Débit").montant("credit", "Crédit")
                .montant("soldeDebiteur", "Solde débiteur").montant("soldeCrediteur", "Solde créditeur");
        if (x.critere().comparatif()) {
            t.montant("soldePrecedent", "Solde N-1");
        }
        TreeMap<String, Object[]> lignes = new TreeMap<>();
        for (LigneBalance l : courante.lignes()) {
            lignes.put(l.compte().valeur(), new Object[]{l.libelle(), l.totalDebit(), l.totalCredit()});
        }
        precedents.forEach((compte, solde) -> lignes.putIfAbsent(compte,
                new Object[]{libellesPrecedents.get(compte), Montants.ZERO, Montants.ZERO}));
        BigDecimal debit = Montants.ZERO;
        BigDecimal credit = Montants.ZERO;
        BigDecimal soldeDebiteur = Montants.ZERO;
        BigDecimal soldeCrediteur = Montants.ZERO;
        for (Map.Entry<String, Object[]> entree : lignes.entrySet()) {
            BigDecimal d = (BigDecimal) entree.getValue()[1];
            BigDecimal c = (BigDecimal) entree.getValue()[2];
            BigDecimal solde = d.subtract(c);
            debit = debit.add(d);
            credit = credit.add(c);
            soldeDebiteur = soldeDebiteur.add(Montants.positif(solde));
            soldeCrediteur = soldeCrediteur.add(Montants.positif(solde.negate()));
            if (x.critere().comparatif()) {
                t.ligne(entree.getKey(), entree.getValue()[0], d, c, Tableau.debiteur(solde), Tableau.crediteur(solde),
                        precedents.get(entree.getKey()));
            } else {
                t.ligne(entree.getKey(), entree.getValue()[0], d, c, Tableau.debiteur(solde), Tableau.crediteur(solde));
            }
        }
        BigDecimal totalPrecedent = precedents.values().stream().reduce(Montants.ZERO, BigDecimal::add);
        if (x.critere().comparatif()) {
            t.total("Total", null, debit, credit, soldeDebiteur, soldeCrediteur, totalPrecedent);
        } else {
            t.total("Total", null, debit, credit, soldeDebiteur, soldeCrediteur);
        }
        if (debit.compareTo(credit) != 0) {
            t.note("Attention : la balance n'est pas équilibrée (écart de " + debit.subtract(credit).toPlainString() + ").");
        }
        return t.construire(x.societe(), x.periode());
    }

    // --- ETA-05 et ETA-07 : journaux, brouillard ---------------------------------------------

    private Etat journal(ContexteEtat x, String code, String titre, boolean avecStatut) {
        List<LigneComptable> lignes = ecritures.lignes(x.dossier().id(), x.lignes());
        Map<String, String> libelles = journaux.tous(x.dossier().id()).stream()
                .collect(Collectors.toMap(Journal::code, Journal::libelle));
        Map<String, List<LigneComptable>> parJournal = lignes.stream()
                .collect(Collectors.groupingBy(LigneComptable::journal, TreeMap::new, Collectors.toList()));

        Tableau t = new Tableau(code, titre)
                .date("date", "Date").entier("mouvement", "Mvt").texte("piece", "Pièce")
                .texte("compte", "Compte").texte("libelle", "Libellé");
        if (avecStatut) {
            t.texte("statut", "Statut");
        }
        t.montant("debit", "Débit").montant("credit", "Crédit");
        BigDecimal totalDebit = Montants.ZERO;
        BigDecimal totalCredit = Montants.ZERO;
        for (Map.Entry<String, List<LigneComptable>> entree : parJournal.entrySet()) {
            t.titre("Journal " + entree.getKey() + " — " + libelles.getOrDefault(entree.getKey(), ""));
            for (LigneComptable l : entree.getValue()) {
                Object mouvement = l.numeroMouvement() == null ? null : l.numeroMouvement().intValue();
                if (avecStatut) {
                    t.ligne(l.date(), mouvement, l.piece(), l.compte(), l.libelleAffiche(), libelleStatut(l.statut()),
                            l.debit(), l.credit());
                } else {
                    t.ligne(l.date(), mouvement, l.piece(), l.compte(), l.libelleAffiche(), l.debit(), l.credit());
                }
            }
            BigDecimal debit = Montants.somme(entree.getValue(), LigneComptable::debit);
            BigDecimal credit = Montants.somme(entree.getValue(), LigneComptable::credit);
            Object[] total = avecStatut
                    ? new Object[]{null, null, null, null, "Total journal " + entree.getKey(), null, debit, credit}
                    : new Object[]{null, null, null, null, "Total journal " + entree.getKey(), debit, credit};
            t.sousTotal(total);
            totalDebit = totalDebit.add(debit);
            totalCredit = totalCredit.add(credit);
        }
        Object[] general = avecStatut
                ? new Object[]{null, null, null, null, "Total général", null, totalDebit, totalCredit}
                : new Object[]{null, null, null, null, "Total général", totalDebit, totalCredit};
        t.total(general);
        return t.construire(x.societe(), x.periode());
    }

    private static String libelleStatut(StatutEcriture statut) {
        return switch (statut) {
            case BROUILLARD -> "Brouillard";
            case SIMULATION -> "Simulation";
            case VALIDEE -> "Validée";
        };
    }

    // --- ETA-06 : centralisateur ---------------------------------------------------------------

    private Etat centralisateur(ContexteEtat x) {
        List<LigneComptable> lignes = ecritures.lignes(x.dossier().id(), x.lignes());
        Map<String, String> libelles = journaux.tous(x.dossier().id()).stream()
                .collect(Collectors.toMap(Journal::code, Journal::libelle));
        Map<String, TreeMap<YearMonth, BigDecimal[]>> parJournal = new TreeMap<>();
        for (LigneComptable l : lignes) {
            BigDecimal[] cumul = parJournal.computeIfAbsent(l.journal(), k -> new TreeMap<>())
                    .computeIfAbsent(YearMonth.from(l.date()), k -> new BigDecimal[]{Montants.ZERO, Montants.ZERO});
            cumul[0] = cumul[0].add(l.debit());
            cumul[1] = cumul[1].add(l.credit());
        }
        Tableau t = new Tableau("centralisateur", "Journal centralisateur")
                .texte("libelle", "Journal / Mois").montant("debit", "Débit").montant("credit", "Crédit");
        BigDecimal totalDebit = Montants.ZERO;
        BigDecimal totalCredit = Montants.ZERO;
        for (Map.Entry<String, TreeMap<YearMonth, BigDecimal[]>> journal : parJournal.entrySet()) {
            t.titre("Journal " + journal.getKey() + " — " + libelles.getOrDefault(journal.getKey(), ""));
            BigDecimal debit = Montants.ZERO;
            BigDecimal credit = Montants.ZERO;
            for (Map.Entry<YearMonth, BigDecimal[]> mois : journal.getValue().entrySet()) {
                t.ligne(String.format("%02d/%d", mois.getKey().getMonthValue(), mois.getKey().getYear()),
                        mois.getValue()[0], mois.getValue()[1]);
                debit = debit.add(mois.getValue()[0]);
                credit = credit.add(mois.getValue()[1]);
            }
            t.sousTotal("Total journal " + journal.getKey(), debit, credit);
            totalDebit = totalDebit.add(debit);
            totalCredit = totalCredit.add(credit);
        }
        t.total("Total général", totalDebit, totalCredit);
        return t.construire(x.societe(), x.periode());
    }

    // --- ETA-08 : TVA détaillée -----------------------------------------------------------------

    private Etat tva(ContexteEtat x) {
        UUID id = x.dossier().id();
        Map<String, FicheTva> fiches = new TreeMap<>();
        Map<String, String> libelles = new HashMap<>();
        for (Compte compte : comptes.tousParNumero(id)) {
            String numero = compte.numero().valeur();
            if (numero.startsWith("4456") || numero.startsWith("4457")) {
                fiches.put(numero, compte.tva() != null ? compte.tva() : FicheTva.parDefaut(compte.numero()));
                libelles.put(numero, compte.libelle());
            }
        }
        List<LigneComptable> lignes = ecritures.lignes(id, x.lignes().surRacine("445")).stream()
                .filter(l -> fiches.containsKey(l.compte())).toList();
        Map<String, List<LigneComptable>> parCompte = lignes.stream()
                .collect(Collectors.groupingBy(LigneComptable::compte, TreeMap::new, Collectors.toList()));

        Tableau t = new Tableau("tva", "TVA détaillée")
                .date("date", "Date").texte("piece", "Pièce").texte("libelle", "Libellé")
                .pourcent("taux", "Taux").montant("base", "Base HT").montant("tva", "TVA");
        BigDecimal collectee = Montants.ZERO;
        BigDecimal deductible = Montants.ZERO;
        for (boolean sectionCollectee : new boolean[]{true, false}) {
            t.titre(sectionCollectee ? "TVA collectée" : "TVA déductible");
            BigDecimal total = Montants.ZERO;
            for (Map.Entry<String, List<LigneComptable>> entree : parCompte.entrySet()) {
                FicheTva fiche = fiches.get(entree.getKey());
                if ((fiche.type() == TypeTva.COLLECTEE) != sectionCollectee
                        || (!sectionCollectee && !fiche.type().estDeductible())) {
                    continue;
                }
                t.titre(entree.getKey() + " — " + libelles.get(entree.getKey()));
                BigDecimal sousTotal = Montants.ZERO;
                for (LigneComptable l : entree.getValue()) {
                    BigDecimal montant = sectionCollectee ? l.credit().subtract(l.debit()) : l.debit().subtract(l.credit());
                    BigDecimal base = fiche.taux() != null && fiche.taux().signum() > 0
                            ? montant.multiply(Montants.CENT).divide(fiche.taux(), 2, RoundingMode.HALF_UP) : null;
                    t.ligne(l.date(), l.piece(), l.libelleAffiche(), fiche.taux(), base, montant);
                    sousTotal = sousTotal.add(montant);
                }
                t.sousTotal(null, null, "Total " + entree.getKey(), null, null, sousTotal);
                total = total.add(sousTotal);
            }
            t.total(null, null, sectionCollectee ? "Total TVA collectée" : "Total TVA déductible", null, null, total);
            if (sectionCollectee) {
                collectee = total;
            } else {
                deductible = total;
            }
        }
        BigDecimal nette = collectee.subtract(deductible);
        t.total(null, null, nette.signum() >= 0 ? "TVA nette à payer" : "Crédit de TVA", null, null, nette.abs());
        return t.construire(x.societe(), x.periode());
    }
}
