package com.macompta.application.service;

import com.macompta.application.port.in.LettrageUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class LettrageService implements LettrageUseCase {

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public LettrageService(EcritureRepository ecritures, CompteRepository comptes, DossierRepository dossiers,
                           Transactions transactions, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public List<LigneComptable> lignes(UUID dossierId, String compte, boolean nonLettreesSeulement) {
        Compte c = lettrable(dossierId, compte);
        CritereLignes critere = CritereLignes.toutes().surCompte(c.numero().valeur());
        return ecritures.lignes(dossierId, nonLettreesSeulement ? critere.nonLettrees() : critere);
    }

    @Override
    public String lettrer(UUID dossierId, Lettrage lettrage) {
        return transactions.executer(() -> {
            Compte compte = lettrable(dossierId, lettrage.compte());
            if (lettrage.lignes() == null || lettrage.lignes().size() < 2 && lettrage.compteEcart() == null) {
                throw new RegleMetierException("Sélectionnez au moins deux lignes à lettrer");
            }
            List<LigneComptable> lignes = ecritures.lignesParId(dossierId, lettrage.lignes());
            if (lignes.size() != lettrage.lignes().size()) {
                throw new IntrouvableException("Certaines lignes à lettrer sont introuvables");
            }
            List<Exercice> exercices = chargeur.exercices(dossierId);
            for (LigneComptable l : lignes) {
                if (!l.compte().equals(compte.numero().valeur())) {
                    throw new RegleMetierException("Toutes les lignes doivent porter sur le compte " + compte.numero());
                }
                if (l.estLettree()) {
                    throw new RegleMetierException("La ligne « " + l.libelleAffiche() + " » est déjà lettrée (" + l.lettrage() + ")");
                }
                exigerExerciceOuvert(exercices, l.date());
            }
            List<UUID> aLettrer = new ArrayList<>(lettrage.lignes());
            BigDecimal ecart = Montants.somme(lignes, LigneComptable::solde);
            if (ecart.signum() != 0) {
                if (lettrage.compteEcart() == null || lettrage.compteEcart().isBlank()) {
                    throw new RegleMetierException("Les lignes ne se soldent pas : écart de " + ecart.abs().toPlainString()
                            + ". Indiquez un compte d'écart pour l'équilibrer.");
                }
                aLettrer.add(equilibrer(dossierId, compte.numero(), new NumeroCompte(lettrage.compteEcart()), ecart,
                        lettrage.dateEcart() == null ? LocalDate.now(horloge) : lettrage.dateEcart()));
            }
            String code = comptes.prochainCodeLettrage(dossierId, compte.numero());
            ecritures.lettrer(dossierId, aLettrer, code);
            return code;
        });
    }

    /** Écriture d'OD qui solde l'écart sur un compte de charge ou de produit ; renvoie la ligne à lettrer. */
    private UUID equilibrer(UUID dossierId, NumeroCompte compte, NumeroCompte compteEcart, BigDecimal ecart, LocalDate date) {
        if (!comptes.existe(dossierId, compteEcart)) {
            throw new RegleMetierException("Compte d'écart inconnu : " + compteEcart);
        }
        chargeur.exigerPeriodeOuverte(dossierId, date);
        LigneEcriture surTiers = ecart.signum() > 0 ? LigneEcriture.credit(compte, ecart) : LigneEcriture.debit(compte, ecart.negate());
        LigneEcriture surEcart = ecart.signum() > 0 ? LigneEcriture.debit(compteEcart, ecart) : LigneEcriture.credit(compteEcart, ecart.negate());
        Ecriture od = Ecriture.saisir(Journal.OPERATIONS_DIVERSES, date, null, "Équilibrage de lettrage " + compte,
                StatutEcriture.BROUILLARD, List.of(surTiers, surEcart));
        ecritures.enregistrer(dossierId, od);
        return surTiers.id();
    }

    @Override
    public void delettrer(UUID dossierId, String compte, String code) {
        Compte c = lettrable(dossierId, compte);
        if (code == null || code.isBlank()) {
            throw new RegleMetierException("Code de lettrage obligatoire");
        }
        List<Exercice> exercices = chargeur.exercices(dossierId);
        ecritures.lignes(dossierId, CritereLignes.toutes().surCompte(c.numero().valeur())).stream()
                .filter(l -> code.equalsIgnoreCase(l.lettrage()))
                .forEach(l -> exigerExerciceOuvert(exercices, l.date()));
        ecritures.delettrer(dossierId, c.numero(), code.strip().toUpperCase());
    }

    @Override
    public ResultatAutomatique automatique(UUID dossierId, Automatique a) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            Mode mode = a.mode() == null ? Mode.REFERENCE : a.mode();
            List<Exercice> exercices = chargeur.exercices(dossierId);
            int comptesTraites = 0;
            int groupes = 0;
            int lignesLettrees = 0;
            for (Compte compte : comptes.tousParNumero(dossierId)) {
                if (!compte.options().lettrable() || !compte.numero().commencePar(a.racine())) {
                    continue;
                }
                CritereLignes critere = new CritereLignes(a.du(), a.au(),
                        CritereLignes.statuts(a.inclureBrouillard(), a.inclureSimulation()), null, null,
                        compte.numero().valeur(), false, null, null);
                List<LigneComptable> lignes = ecritures.lignes(dossierId, critere).stream()
                        .filter(l -> exercices.stream().anyMatch(e -> !e.cloture() && e.contient(l.date())))
                        .toList();
                List<List<LigneComptable>> trouves = switch (mode) {
                    case REFERENCE -> parReference(lignes);
                    case MONTANT -> parMontant(lignes);
                    case SOLDE_NUL -> lignes.size() >= 2 && Montants.somme(lignes, LigneComptable::solde).signum() == 0
                            ? List.of(lignes) : List.of();
                };
                if (!trouves.isEmpty()) {
                    comptesTraites++;
                }
                for (List<LigneComptable> groupe : trouves) {
                    ecritures.lettrer(dossierId, groupe.stream().map(LigneComptable::ligneId).toList(),
                            comptes.prochainCodeLettrage(dossierId, compte.numero()));
                    groupes++;
                    lignesLettrees += groupe.size();
                }
            }
            return new ResultatAutomatique(comptesTraites, groupes, lignesLettrees);
        });
    }

    /** Lignes de même référence dont la somme est nulle (LET-02). */
    static List<List<LigneComptable>> parReference(List<LigneComptable> lignes) {
        Map<String, List<LigneComptable>> parRef = new LinkedHashMap<>();
        for (LigneComptable l : lignes) {
            if (l.reference() != null) {
                parRef.computeIfAbsent(l.reference().toUpperCase(), r -> new ArrayList<>()).add(l);
            }
        }
        return parRef.values().stream()
                .filter(g -> g.size() >= 2 && Montants.somme(g, LigneComptable::solde).signum() == 0)
                .toList();
    }

    /** Paires débit / crédit de même montant, les plus anciennes d'abord (LET-02). */
    static List<List<LigneComptable>> parMontant(List<LigneComptable> lignes) {
        List<LigneComptable> debits = new ArrayList<>(lignes.stream().filter(l -> l.debit().signum() > 0)
                .sorted(Comparator.comparing(LigneComptable::date)).toList());
        List<LigneComptable> credits = new ArrayList<>(lignes.stream().filter(l -> l.credit().signum() > 0)
                .sorted(Comparator.comparing(LigneComptable::date)).toList());
        List<List<LigneComptable>> paires = new ArrayList<>();
        for (LigneComptable debit : debits) {
            credits.stream().filter(c -> c.credit().compareTo(debit.debit()) == 0).findFirst().ifPresent(credit -> {
                paires.add(List.of(debit, credit));
                credits.remove(credit);
            });
        }
        return paires;
    }

    private static void exigerExerciceOuvert(List<Exercice> exercices, LocalDate date) {
        exercices.stream().filter(e -> e.contient(date)).findFirst().ifPresent(e -> {
            if (e.cloture()) {
                throw new RegleMetierException("La ligne du " + Dates.fr(date) + " appartient à l'exercice clôturé "
                        + e.libelle() + " : utilisez ses à-nouveaux");
            }
        });
    }

    private Compte lettrable(UUID dossierId, String numero) {
        chargeur.dossier(dossierId);
        NumeroCompte n = new NumeroCompte(numero);
        Compte compte = comptes.parNumero(dossierId, n).orElseThrow(() -> new IntrouvableException("Compte inconnu : " + n));
        if (!compte.options().lettrable()) {
            throw new RegleMetierException("Le compte " + n + " n'est pas lettrable (option du compte)");
        }
        return compte;
    }
}
