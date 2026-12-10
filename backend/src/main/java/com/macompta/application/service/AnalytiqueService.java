package com.macompta.application.service;

import com.macompta.application.port.in.AnalytiqueUseCase;
import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CodeAnalytique;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.LigneComptable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class AnalytiqueService implements AnalytiqueUseCase {

    private final AnalytiqueRepository analytique;
    private final EcritureRepository ecritures;
    private final ChargeurDossier chargeur;

    public AnalytiqueService(AnalytiqueRepository analytique, EcritureRepository ecritures, DossierRepository dossiers) {
        this.analytique = Objects.requireNonNull(analytique);
        this.ecritures = Objects.requireNonNull(ecritures);
        this.chargeur = new ChargeurDossier(dossiers);
    }

    @Override
    public List<CodeAnalytique> codes(UUID dossierId) {
        chargeur.dossier(dossierId);
        return analytique.tous(dossierId);
    }

    @Override
    public CodeAnalytique enregistrer(UUID dossierId, CodeAnalytique code) {
        chargeur.dossier(dossierId);
        analytique.enregistrer(dossierId, code);
        return code;
    }

    @Override
    public void supprimer(UUID dossierId, String code) {
        chargeur.dossier(dossierId);
        String c = existant(dossierId, code).code();
        if (analytique.estUtilise(dossierId, c)) {
            throw new RegleMetierException("Le code analytique " + c + " est utilisé : suppression impossible");
        }
        analytique.supprimer(dossierId, c);
    }

    @Override
    public void definirBudget(UUID dossierId, UUID exerciceId, String code, BigDecimal montant) {
        chargeur.exercice(dossierId, exerciceId);
        CodeAnalytique existant = existant(dossierId, code);
        if (!existant.budgetaire()) {
            throw new RegleMetierException("Le code " + existant.code() + " n'est pas budgétaire");
        }
        if (montant != null && montant.signum() < 0) {
            throw new RegleMetierException("Un budget est un montant positif");
        }
        analytique.definirBudget(dossierId, exerciceId, existant.code(),
                montant == null || montant.signum() == 0 ? null : Montants.arrondi(montant));
    }

    @Override
    public SuiviBudgetaire suivi(UUID dossierId, UUID exerciceId, boolean inclureBrouillard) {
        Exercice exercice = chargeur.exercice(dossierId, exerciceId);
        Map<String, BigDecimal> budgets = analytique.budgets(dossierId, exerciceId);
        Map<String, BigDecimal> realises = lignesDeGestion(dossierId, exercice.debut(), exercice.fin(), inclureBrouillard)
                .stream().filter(l -> l.analytique() != null)
                .collect(Collectors.groupingBy(LigneComptable::analytique, TreeMap::new,
                        Collectors.reducing(Montants.ZERO, LigneComptable::solde, BigDecimal::add)));
        List<LigneSuivi> lignes = new ArrayList<>();
        for (CodeAnalytique code : analytique.tous(dossierId)) {
            if (!code.budgetaire()) {
                continue;
            }
            BigDecimal budget = Montants.ouZero(budgets.get(code.code()));
            BigDecimal realise = Montants.ouZero(realises.get(code.code())).abs();
            BigDecimal pourcentage = budget.signum() == 0 ? null
                    : realise.multiply(Montants.CENT).divide(budget, 1, RoundingMode.HALF_UP);
            lignes.add(new LigneSuivi(code.code(), code.libelle(), budget, realise, budget.subtract(realise), pourcentage));
        }
        return new SuiviBudgetaire(exercice.id(), exercice.libelle(), lignes,
                Montants.somme(lignes, LigneSuivi::budget), Montants.somme(lignes, LigneSuivi::realise));
    }

    @Override
    public List<LigneComptable> consultation(UUID dossierId, String code, LocalDate du, LocalDate au, boolean inclureBrouillard) {
        chargeur.dossier(dossierId);
        String c = existant(dossierId, code).code();
        return ecritures.lignes(dossierId, new CritereLignes(du, au, CritereLignes.statuts(inclureBrouillard, inclureBrouillard),
                null, null, null, null, null, c));
    }

    @Override
    public BalanceAnalytique balance(UUID dossierId, LocalDate du, LocalDate au, boolean inclureBrouillard) {
        chargeur.dossier(dossierId);
        Map<String, String> libelles = analytique.tous(dossierId).stream()
                .collect(Collectors.toMap(CodeAnalytique::code, CodeAnalytique::libelle));
        Map<String, List<LigneComptable>> parCode = new TreeMap<>();
        List<LigneComptable> nonVentilees = new ArrayList<>();
        for (LigneComptable ligne : lignesDeGestion(dossierId, du, au, inclureBrouillard)) {
            if (ligne.analytique() == null) {
                nonVentilees.add(ligne);
            } else {
                parCode.computeIfAbsent(ligne.analytique(), k -> new ArrayList<>()).add(ligne);
            }
        }
        List<Section> sections = new ArrayList<>();
        parCode.forEach((code, lignes) -> sections.add(section(code, libelles.getOrDefault(code, code), lignes)));
        if (!nonVentilees.isEmpty()) {
            sections.add(section(null, "Non ventilé", nonVentilees));
        }
        return new BalanceAnalytique(du, au, sections);
    }

    private static Section section(String code, String libelle, List<LigneComptable> lignes) {
        Map<String, List<LigneComptable>> parCompte = lignes.stream()
                .collect(Collectors.groupingBy(LigneComptable::compte, TreeMap::new, Collectors.toList()));
        List<CompteVentile> comptes = new ArrayList<>();
        parCompte.forEach((compte, ls) -> {
            BigDecimal debit = Montants.somme(ls, LigneComptable::debit);
            BigDecimal credit = Montants.somme(ls, LigneComptable::credit);
            comptes.add(new CompteVentile(compte, ls.getFirst().libelleCompte(), debit, credit, debit.subtract(credit)));
        });
        Function<String, BigDecimal> soldeClasse = classe -> comptes.stream()
                .filter(c -> c.compte().startsWith(classe)).map(CompteVentile::solde).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal charges = soldeClasse.apply("6");
        BigDecimal produits = soldeClasse.apply("7").negate();
        return new Section(code, libelle, comptes, charges, produits, produits.subtract(charges));
    }

    /** Lignes des comptes de charges et de produits (classes 6 et 7) d'une période. */
    private List<LigneComptable> lignesDeGestion(UUID dossierId, LocalDate du, LocalDate au, boolean inclureBrouillard) {
        CritereLignes critere = CritereLignes.periode(du, au, CritereLignes.statuts(inclureBrouillard, inclureBrouillard));
        List<LigneComptable> lignes = new ArrayList<>(ecritures.lignes(dossierId, critere.surRacine("6")));
        lignes.addAll(ecritures.lignes(dossierId, critere.surRacine("7")));
        return lignes;
    }

    private CodeAnalytique existant(UUID dossierId, String code) {
        String c = code == null ? "" : code.strip().toUpperCase();
        return analytique.tous(dossierId).stream().filter(x -> x.code().equals(c)).findFirst()
                .orElseThrow(() -> new IntrouvableException("Code analytique inconnu : " + code));
    }
}
