package com.macompta.application.service;

import com.macompta.application.port.in.SaisieUseCase;
import com.macompta.application.port.in.TvaUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DeclarationTvaRepository;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.DeclarationTva;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.FicheTva;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.StatutEcriture;
import com.macompta.domain.model.TypeJournal;
import com.macompta.domain.model.TypeTva;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

public class TvaService implements TvaUseCase {

    /** Pièce des écritures de liquidation : elles sont écartées du calcul de l'état préparatoire. */
    private static final String PIECE_LIQUIDATION = "TVA-LIQ-";

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final DeclarationTvaRepository declarations;
    private final SaisieUseCase saisie;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public TvaService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                      DeclarationTvaRepository declarations, SaisieUseCase saisie, DossierRepository dossiers,
                      Transactions transactions, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.declarations = Objects.requireNonNull(declarations);
        this.saisie = Objects.requireNonNull(saisie);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    /** Résultat du calcul : l'état et les soldes par compte nécessaires à la liquidation. */
    private record Calcul(EtatTva etat, Map<String, BigDecimal> creditsAnterieurs, Map<String, BigDecimal> acomptes) {
    }

    // --- TVA-01 : état préparatoire ------------------------------------------------------------

    @Override
    public EtatTva etat(UUID dossierId, DeclarationTva.Type type, LocalDate du, LocalDate au, boolean inclureBrouillard) {
        return calculer(dossierId, type, du, au, inclureBrouillard).etat();
    }

    private Calcul calculer(UUID dossierId, DeclarationTva.Type type, LocalDate du, LocalDate au, boolean brouillard) {
        Dossier dossier = chargeur.dossier(dossierId);
        if (!dossier.tva().assujetti()) {
            throw new RegleMetierException("Le dossier n'est pas assujetti à la TVA");
        }
        if (type == null || type == DeclarationTva.Type.ACOMPTE) {
            throw new RegleMetierException("Type de déclaration : CA3 (mensuelle ou trimestrielle) ou CA12 (annuelle)");
        }
        if (du == null || au == null || au.isBefore(du)) {
            throw new RegleMetierException("Période de déclaration invalide");
        }
        Set<StatutEcriture> statuts = CritereLignes.statuts(brouillard, brouillard);
        Map<String, Compte> plan = plan(dossierId);

        Map<String, BigDecimal> collectee = new TreeMap<>();
        Map<String, BigDecimal> deductible = new TreeMap<>();
        Map<String, BigDecimal> acomptes = new TreeMap<>();
        for (LigneComptable l : ecritures.lignes(dossierId, CritereLignes.periode(du, au, statuts).surRacine("445"))) {
            if (l.piece() != null && l.piece().startsWith(PIECE_LIQUIDATION)) {
                continue;
            }
            Compte compte = plan.get(l.compte());
            TypeTva nature = fiche(compte).type();
            if (nature == TypeTva.COLLECTEE) {
                collectee.merge(l.compte(), l.credit().subtract(l.debit()), BigDecimal::add);
            } else if (nature.estDeductible()) {
                deductible.merge(l.compte(), l.debit().subtract(l.credit()), BigDecimal::add);
            } else if (nature == TypeTva.ACOMPTE && type == DeclarationTva.Type.CA12) {
                acomptes.merge(l.compte(), l.solde(), BigDecimal::add);
            }
        }
        Map<String, BigDecimal> creditsAnterieurs = new TreeMap<>();
        for (LigneComptable l : ecritures.lignes(dossierId,
                CritereLignes.periode(null, du.minusDays(1), statuts).surRacine("445"))) {
            if (fiche(plan.get(l.compte())).type() == TypeTva.CREDIT) {
                creditsAnterieurs.merge(l.compte(), l.solde(), BigDecimal::add);
            }
        }
        creditsAnterieurs.values().removeIf(v -> v.signum() <= 0);
        acomptes.values().removeIf(v -> v.signum() <= 0);

        List<LigneTva> lignesCollectee = lignes(collectee, plan);
        List<LigneTva> lignesDeductible = lignes(deductible, plan);
        BigDecimal totalCollectee = Montants.somme(lignesCollectee, LigneTva::tva);
        BigDecimal totalDeductible = Montants.somme(lignesDeductible, LigneTva::tva);
        BigDecimal creditAnterieur = creditsAnterieurs.values().stream().reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal versements = acomptes.values().stream().reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal net = totalCollectee.subtract(totalDeductible).subtract(creditAnterieur).subtract(versements);
        EtatTva etat = new EtatTva(type, du, au, lignesCollectee, lignesDeductible, totalCollectee, totalDeductible,
                creditAnterieur, versements, Montants.positif(net), Montants.positif(net.negate()));
        return new Calcul(etat, creditsAnterieurs, acomptes);
    }

    private static List<LigneTva> lignes(Map<String, BigDecimal> montants, Map<String, Compte> plan) {
        List<LigneTva> lignes = new ArrayList<>();
        montants.forEach((numero, tva) -> {
            Compte compte = plan.get(numero);
            BigDecimal taux = fiche(compte).taux();
            BigDecimal base = taux != null && taux.signum() > 0
                    ? tva.multiply(Montants.CENT).divide(taux, 2, RoundingMode.HALF_UP) : null;
            lignes.add(new LigneTva(numero, compte.libelle(), taux, base, Montants.arrondi(tva)));
        });
        return lignes;
    }

    private static FicheTva fiche(Compte compte) {
        return compte.tva() != null ? compte.tva() : FicheTva.parDefaut(compte.numero());
    }

    private Map<String, Compte> plan(UUID dossierId) {
        return comptes.tousParNumero(dossierId).stream().collect(Collectors.toMap(c -> c.numero().valeur(), c -> c));
    }

    // --- TVA-02 : déclarations -----------------------------------------------------------------

    @Override
    public DeclarationTva declarer(UUID dossierId, DeclarationTva.Type type, LocalDate du, LocalDate au) {
        return transactions.executer(() -> {
            EtatTva etat = calculer(dossierId, type, du, au, false).etat();
            for (DeclarationTva existante : declarations.toutes(dossierId)) {
                if (existante.type() != DeclarationTva.Type.ACOMPTE
                        && !existante.debut().isAfter(au) && !existante.fin().isBefore(du)) {
                    throw new RegleMetierException("Une déclaration couvre déjà la période du "
                            + Dates.fr(existante.debut()) + " au " + Dates.fr(existante.fin()));
                }
            }
            DeclarationTva declaration = new DeclarationTva(UUID.randomUUID(), type, du, au, etat.totalCollectee(),
                    etat.totalDeductible(), etat.creditAnterieur(), etat.tvaDue(), etat.creditAReporter(),
                    detail(etat), null, horloge.instant());
            declarations.enregistrer(dossierId, declaration);
            return declaration;
        });
    }

    private static String detail(EtatTva etat) {
        StringBuilder texte = new StringBuilder();
        texte.append("TVA collectée\n");
        etat.collectee().forEach(l -> texte.append(ligne(l)));
        texte.append("TVA déductible\n");
        etat.deductible().forEach(l -> texte.append(ligne(l)));
        texte.append("Crédit de TVA antérieur : ").append(etat.creditAnterieur().toPlainString()).append('\n');
        if (etat.acomptes().signum() != 0) {
            texte.append("Acomptes versés : ").append(etat.acomptes().toPlainString()).append('\n');
        }
        return texte.toString();
    }

    private static String ligne(LigneTva l) {
        return "  " + l.compte() + " " + l.libelle() + (l.taux() == null ? "" : " (" + l.taux().toPlainString() + " %)")
                + " : " + l.tva().toPlainString() + "\n";
    }

    @Override
    public List<DeclarationTva> declarations(UUID dossierId) {
        chargeur.dossier(dossierId);
        return declarations.toutes(dossierId);
    }

    @Override
    public void supprimer(UUID dossierId, UUID declarationId) {
        chargeur.dossier(dossierId);
        DeclarationTva declaration = declaration(dossierId, declarationId);
        if (declaration.ecritureId() != null) {
            throw new RegleMetierException("L'écriture de liquidation existe : contrepassez-la avant de supprimer la déclaration");
        }
        declarations.supprimer(dossierId, declarationId);
    }

    private DeclarationTva declaration(UUID dossierId, UUID declarationId) {
        return declarations.parId(dossierId, declarationId)
                .orElseThrow(() -> new IntrouvableException("Déclaration de TVA inconnue : " + declarationId));
    }

    // --- TVA-03 : liquidation ------------------------------------------------------------------

    @Override
    public Ecriture liquider(UUID dossierId, UUID declarationId, Operation operation) {
        return transactions.executer(() -> {
            DeclarationTva declaration = declaration(dossierId, declarationId);
            if (declaration.type() == DeclarationTva.Type.ACOMPTE) {
                throw new RegleMetierException("Un acompte ne se liquide pas");
            }
            if (declaration.ecritureId() != null) {
                throw new RegleMetierException("Cette déclaration est déjà liquidée");
            }
            Calcul calcul = calculer(dossierId, declaration.type(), declaration.debut(), declaration.fin(), false);
            EtatTva etat = calcul.etat();
            if (etat.tvaDue().compareTo(declaration.tvaDue()) != 0
                    || etat.creditAReporter().compareTo(declaration.creditAReporter()) != 0) {
                throw new RegleMetierException("Les écritures de TVA ont changé depuis la déclaration : "
                        + "supprimez-la et refaites-la");
            }
            Map<String, Compte> plan = plan(dossierId);
            List<SaisieUseCase.Ligne> lignes = new ArrayList<>();
            BigDecimal debits = Montants.ZERO;
            BigDecimal credits = Montants.ZERO;
            for (LigneTva l : etat.collectee()) {            // solde créditeur à débiter
                lignes.add(l.tva().signum() >= 0 ? SaisieUseCase.Ligne.debit(l.compte(), l.tva())
                        : SaisieUseCase.Ligne.credit(l.compte(), l.tva().negate()));
                debits = debits.add(l.tva());
            }
            for (LigneTva l : etat.deductible()) {           // solde débiteur à créditer
                lignes.add(l.tva().signum() >= 0 ? SaisieUseCase.Ligne.credit(l.compte(), l.tva())
                        : SaisieUseCase.Ligne.debit(l.compte(), l.tva().negate()));
                credits = credits.add(l.tva());
            }
            for (Map.Entry<String, BigDecimal> e : calcul.creditsAnterieurs().entrySet()) {
                lignes.add(SaisieUseCase.Ligne.credit(e.getKey(), e.getValue()));
                credits = credits.add(e.getValue());
            }
            for (Map.Entry<String, BigDecimal> e : calcul.acomptes().entrySet()) {
                lignes.add(SaisieUseCase.Ligne.credit(e.getKey(), e.getValue()));
                credits = credits.add(e.getValue());
            }
            BigDecimal ecart = debits.subtract(credits);
            if (ecart.signum() > 0) {
                lignes.add(SaisieUseCase.Ligne.credit(compteDeType(plan, TypeTva.A_DECAISSER, "445510"), ecart));
            } else if (ecart.signum() < 0) {
                lignes.add(SaisieUseCase.Ligne.debit(compteDeType(plan, TypeTva.CREDIT, "445670"), ecart.negate()));
            }
            if (lignes.size() < 2) {
                throw new RegleMetierException("Aucun mouvement de TVA à liquider sur la période");
            }
            LocalDate date = operation != null && operation.date() != null ? operation.date() : declaration.fin();
            String journal = operation != null && operation.journal() != null ? operation.journal() : Journal.OPERATIONS_DIVERSES;
            Ecriture ecriture = saisie.saisir(dossierId, new SaisieUseCase.Saisie(journal, date,
                    PIECE_LIQUIDATION + declaration.id().toString().substring(0, 6),
                    "Liquidation de la TVA du " + Dates.fr(declaration.debut()) + " au " + Dates.fr(declaration.fin()),
                    statut(operation == null ? null : operation.statut()), lignes, false, false));
            declarations.rattacherEcriture(dossierId, declarationId, ecriture.id());
            return ecriture;
        });
    }

    // --- TVA-04 : règlement, acomptes, remboursements ---------------------------------------------

    @Override
    public Ecriture payer(UUID dossierId, UUID declarationId, Reglement reglement) {
        return transactions.executer(() -> {
            DeclarationTva declaration = declaration(dossierId, declarationId);
            if (declaration.ecritureId() == null) {
                throw new RegleMetierException("Générez d'abord l'écriture de liquidation de la déclaration");
            }
            if (declaration.tvaDue().signum() <= 0) {
                throw new RegleMetierException("Cette déclaration ne comporte aucune TVA à payer");
            }
            BigDecimal montant = reglement.montant() != null ? reglement.montant() : declaration.tvaDue();
            if (montant.signum() <= 0 || montant.compareTo(declaration.tvaDue()) > 0) {
                throw new RegleMetierException("Le règlement doit être compris entre 0,01 et " + declaration.tvaDue().toPlainString());
            }
            Map<String, Compte> plan = plan(dossierId);
            String adecaisser = compteDeType(plan, TypeTva.A_DECAISSER, "445510");
            exigerSolde(dossierId, adecaisser, montant, true);
            String banque = banque(plan, reglement.banque());
            return saisie.saisir(dossierId, new SaisieUseCase.Saisie(journalBanque(dossierId, reglement.journal(), banque),
                    dateOuAujourdhui(reglement.date()), null,
                    "Règlement de la TVA du " + Dates.fr(declaration.debut()) + " au " + Dates.fr(declaration.fin()),
                    statut(reglement.statut()),
                    List.of(SaisieUseCase.Ligne.debit(adecaisser, montant), SaisieUseCase.Ligne.credit(banque, montant)),
                    false, false));
        });
    }

    @Override
    public DeclarationTva verserAcompte(UUID dossierId, Acompte acompte) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            if (acompte.montant() == null || acompte.montant().signum() <= 0) {
                throw new RegleMetierException("Le montant de l'acompte doit être positif");
            }
            Map<String, Compte> plan = plan(dossierId);
            LocalDate date = dateOuAujourdhui(acompte.date());
            String banque = banque(plan, acompte.banque());
            Ecriture ecriture = saisie.saisir(dossierId, new SaisieUseCase.Saisie(
                    journalBanque(dossierId, acompte.journal(), banque), date, null,
                    "Acompte de TVA du " + Dates.fr(date), statut(acompte.statut()),
                    List.of(SaisieUseCase.Ligne.debit(compteDeType(plan, TypeTva.ACOMPTE, "445810"), acompte.montant()),
                            SaisieUseCase.Ligne.credit(banque, acompte.montant())), false, false));
            DeclarationTva declaration = new DeclarationTva(UUID.randomUUID(), DeclarationTva.Type.ACOMPTE, date, date,
                    Montants.ZERO, Montants.ZERO, Montants.ZERO, Montants.arrondi(acompte.montant()), Montants.ZERO,
                    "Acompte de TVA versé le " + Dates.fr(date), ecriture.id(), horloge.instant());
            declarations.enregistrer(dossierId, declaration);
            return declaration;
        });
    }

    @Override
    public Ecriture demanderRemboursement(UUID dossierId, Remboursement remboursement) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            if (remboursement.montant() == null || remboursement.montant().signum() <= 0) {
                throw new RegleMetierException("Le montant du remboursement doit être positif");
            }
            Map<String, Compte> plan = plan(dossierId);
            String credit = compteDeType(plan, TypeTva.CREDIT, "445670");
            exigerSolde(dossierId, credit, remboursement.montant(), false);
            return saisie.saisir(dossierId, new SaisieUseCase.Saisie(
                    remboursement.journal() != null ? remboursement.journal() : Journal.OPERATIONS_DIVERSES,
                    dateOuAujourdhui(remboursement.date()), null, "Demande de remboursement de crédit de TVA",
                    statut(remboursement.statut()),
                    List.of(SaisieUseCase.Ligne.debit(compteDeType(plan, TypeTva.REMBOURSEMENT, "445830"), remboursement.montant()),
                            SaisieUseCase.Ligne.credit(credit, remboursement.montant())), false, false));
        });
    }

    @Override
    public Ecriture encaisserRemboursement(UUID dossierId, Reglement reglement) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            if (reglement.montant() == null || reglement.montant().signum() <= 0) {
                throw new RegleMetierException("Le montant du remboursement reçu doit être positif");
            }
            Map<String, Compte> plan = plan(dossierId);
            String demande = compteDeType(plan, TypeTva.REMBOURSEMENT, "445830");
            exigerSolde(dossierId, demande, reglement.montant(), false);
            String banque = banque(plan, reglement.banque());
            return saisie.saisir(dossierId, new SaisieUseCase.Saisie(journalBanque(dossierId, reglement.journal(), banque),
                    dateOuAujourdhui(reglement.date()), null, "Remboursement de crédit de TVA reçu", statut(reglement.statut()),
                    List.of(SaisieUseCase.Ligne.debit(banque, reglement.montant()),
                            SaisieUseCase.Ligne.credit(demande, reglement.montant())), false, false));
        });
    }

    // --- Outils ---------------------------------------------------------------------------------

    /** Le solde du compte (validé) doit couvrir le montant : créditeur si {@code crediteur}, sinon débiteur. */
    private void exigerSolde(UUID dossierId, String compte, BigDecimal montant, boolean crediteur) {
        BigDecimal solde = ecritures.lignes(dossierId, CritereLignes.periode(null, null, CritereLignes.statuts(false, false))
                        .surCompte(compte)).stream().map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal disponible = crediteur ? solde.negate() : solde;
        if (disponible.compareTo(montant) < 0) {
            throw new RegleMetierException("Le compte " + compte + " ne présente que " + Montants.positif(disponible).toPlainString()
                    + " " + (crediteur ? "au crédit" : "au débit") + " en écritures validées");
        }
    }

    private static String compteDeType(Map<String, Compte> plan, TypeTva type, String prefere) {
        Compte compte = plan.get(prefere);
        if (compte != null && fiche(compte).type() == type) {
            return prefere;
        }
        return plan.values().stream().filter(c -> fiche(c).type() == type).map(c -> c.numero().valeur()).sorted().findFirst()
                .orElseThrow(() -> new RegleMetierException("Aucun compte de TVA de type « " + type.libelle()
                        + " » : créez-le dans le plan comptable"));
    }

    private static String banque(Map<String, Compte> plan, String demandee) {
        if (demandee != null && !demandee.isBlank()) {
            if (!plan.containsKey(demandee.strip().toUpperCase())) {
                throw new RegleMetierException("Compte de banque inconnu : " + demandee);
            }
            return demandee.strip().toUpperCase();
        }
        if (plan.containsKey("512000")) {
            return "512000";
        }
        return plan.values().stream().filter(c -> c.numero().valeur().startsWith("512")).map(c -> c.numero().valeur())
                .sorted().findFirst().orElseThrow(() -> new RegleMetierException("Aucun compte de banque dans le plan comptable"));
    }

    private String journalBanque(UUID dossierId, String demande, String banque) {
        if (demande != null && !demande.isBlank()) {
            return demande;
        }
        List<Journal> banques = journaux.tous(dossierId).stream().filter(j -> j.type() == TypeJournal.BANQUE).toList();
        return banques.stream().filter(j -> j.contrepartie() != null && j.contrepartie().valeur().equals(banque)).findFirst()
                .or(() -> banques.stream().findFirst()).map(Journal::code).orElse(Journal.OPERATIONS_DIVERSES);
    }

    private LocalDate dateOuAujourdhui(LocalDate date) {
        return date != null ? date : LocalDate.now(horloge);
    }

    private static StatutEcriture statut(StatutEcriture statut) {
        return statut != null ? statut : StatutEcriture.BROUILLARD;
    }
}
