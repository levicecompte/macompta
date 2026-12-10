package com.macompta.application.service;

import com.macompta.application.port.in.AccueilUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

public class AccueilService implements AccueilUseCase {

    private static final int LIMITE_RECHERCHE = 20;

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public AccueilService(EcritureRepository ecritures, CompteRepository comptes, DossierRepository dossiers, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public TableauDeBord tableauDeBord(UUID dossierId, UUID exerciceId) {
        Dossier dossier = chargeur.dossier(dossierId);
        LocalDate aujourdhui = LocalDate.now(horloge);
        Exercice exercice = chargeur.exerciceOuCourant(dossierId, exerciceId, aujourdhui);
        List<LigneComptable> toutes = ecritures.lignes(dossierId, CritereLignes.periode(exercice.debut(), exercice.fin(), null));
        List<LigneComptable> validees = toutes.stream().filter(l -> l.statut() == StatutEcriture.VALIDEE).toList();

        BigDecimal produits = validees.stream().filter(l -> l.compte().startsWith("7"))
                .map(l -> l.credit().subtract(l.debit())).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal charges = validees.stream().filter(l -> l.compte().startsWith("6"))
                .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal tresorerie = somme(validees, l -> l.numeroCompte().categorie().estTresorerie());
        BigDecimal creances = somme(validees, l -> l.compte().startsWith("41"));
        BigDecimal dettes = somme(validees, l -> l.compte().startsWith("40")).negate();
        BigDecimal enRetard = validees.stream()
                .filter(l -> l.compte().startsWith("41") && l.lettrage() == null && l.solde().signum() > 0)
                .filter(l -> (l.echeance() != null ? l.echeance() : l.date()).isBefore(aujourdhui))
                .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal tvaCollectee = validees.stream().filter(l -> l.compte().startsWith("4457"))
                .map(l -> l.credit().subtract(l.debit())).reduce(Montants.ZERO, BigDecimal::add);
        BigDecimal tvaDeductible = validees.stream().filter(l -> l.compte().startsWith("4456"))
                .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);

        long brouillard = ecrituresDistinctes(toutes, StatutEcriture.BROUILLARD);
        long simulation = ecrituresDistinctes(toutes, StatutEcriture.SIMULATION);
        Map<String, Compte> plan = comptes.tousParNumero(dossierId).stream()
                .collect(Collectors.toMap(c -> c.numero().valeur(), c -> c));
        long nonLettrees = validees.stream().filter(l -> plan.get(l.compte()).options().lettrable() && l.lettrage() == null).count();
        long nonPointees = validees.stream().filter(l -> plan.get(l.compte()).options().pointable() && l.pointage() == null).count();

        List<Mois> mois = mensuel(exercice, toutes);
        List<Alerte> alertes = alertes(dossier, exercice, aujourdhui, brouillard, simulation, enRetard, nonPointees, validees);
        return new TableauDeBord(dossierId, dossier.societe().raisonSociale(), dossier.demonstration(), exercice, produits,
                charges, produits.subtract(charges), tresorerie, creances, enRetard, dettes, tvaCollectee, tvaDeductible,
                brouillard, simulation, nonLettrees, nonPointees, mois, alertes);
    }

    private static BigDecimal somme(List<LigneComptable> lignes, java.util.function.Predicate<LigneComptable> filtre) {
        return lignes.stream().filter(filtre).map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
    }

    private static long ecrituresDistinctes(List<LigneComptable> lignes, StatutEcriture statut) {
        return lignes.stream().filter(l -> l.statut() == statut).map(LigneComptable::ecritureId).distinct().count();
    }

    private static List<Mois> mensuel(Exercice exercice, List<LigneComptable> toutes) {
        Map<YearMonth, List<LigneComptable>> parMois = toutes.stream().filter(l -> l.statut() == StatutEcriture.VALIDEE)
                .collect(Collectors.groupingBy(l -> YearMonth.from(l.date()), TreeMap::new, Collectors.toList()));
        List<Mois> resultat = new ArrayList<>();
        BigDecimal tresorerie = Montants.ZERO;
        for (YearMonth m = YearMonth.from(exercice.debut()); !m.isAfter(YearMonth.from(exercice.fin())); m = m.plusMonths(1)) {
            List<LigneComptable> lignes = parMois.getOrDefault(m, List.of());
            BigDecimal produits = lignes.stream().filter(l -> l.compte().startsWith("7"))
                    .map(l -> l.credit().subtract(l.debit())).reduce(Montants.ZERO, BigDecimal::add);
            BigDecimal charges = lignes.stream().filter(l -> l.compte().startsWith("6"))
                    .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
            tresorerie = tresorerie.add(somme(lignes, l -> l.numeroCompte().categorie().estTresorerie()));
            resultat.add(new Mois(String.format("%02d/%d", m.getMonthValue(), m.getYear()), produits, charges, tresorerie));
        }
        return resultat;
    }

    private List<Alerte> alertes(Dossier dossier, Exercice exercice, LocalDate aujourdhui, long brouillard, long simulation,
                                 BigDecimal enRetard, long nonPointees, List<LigneComptable> validees) {
        List<Alerte> alertes = new ArrayList<>();
        if (exercice.cloture()) {
            alertes.add(new Alerte(Niveau.INFORMATION, "L'exercice " + exercice.libelle() + " est clôturé : lecture seule", null));
        } else if (exercice.fin().isBefore(aujourdhui)) {
            alertes.add(new Alerte(Niveau.ALERTE, "L'exercice " + exercice.libelle() + " est échu et n'est pas clôturé", "cloture"));
        } else if (ChronoUnit.DAYS.between(aujourdhui, exercice.fin()) <= 30) {
            alertes.add(new Alerte(Niveau.INFORMATION, "L'exercice se termine le " + Dates.fr(exercice.fin()) + " : préparez la clôture", "cloture"));
        }
        if (brouillard > 0) {
            alertes.add(new Alerte(Niveau.ATTENTION, brouillard + " écriture(s) en brouillard à valider", "ecritures"));
        }
        if (simulation > 0) {
            alertes.add(new Alerte(Niveau.INFORMATION, simulation + " écriture(s) en simulation", "ecritures"));
        }
        if (enRetard.signum() > 0) {
            alertes.add(new Alerte(Niveau.ATTENTION, "Créances clients échues : " + enRetard.toPlainString() + " " + dossier.comptabilite().monnaie(),
                    "etats"));
        }
        if (nonPointees > 0) {
            alertes.add(new Alerte(Niveau.INFORMATION, nonPointees + " ligne(s) de banque non pointées", "banque"));
        }
        BigDecimal attente = validees.stream().filter(l -> l.compte().equals(dossier.comptabilite().compteAttente().valeur()))
                .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
        if (attente.signum() != 0) {
            alertes.add(new Alerte(Niveau.ATTENTION, "Le compte d'attente présente un solde de " + attente.toPlainString(), "ecritures"));
        }
        if (!dossier.societe().mentionsLegalesCompletes()) {
            alertes.add(new Alerte(Niveau.INFORMATION,
                    "Forme juridique, capital et RCS manquent : ils sont exigés sur les lettres de relance", "parametres"));
        }
        return alertes;
    }

    @Override
    public ResultatRecherche rechercher(UUID dossierId, String texte) {
        chargeur.dossier(dossierId);
        String recherche = texte == null ? "" : texte.strip();
        if (recherche.length() < 2) {
            return new ResultatRecherche(List.of(), List.of());
        }
        String normalise = normaliser(recherche);
        List<Compte> trouves = comptes.tousParNumero(dossierId).stream()
                .filter(c -> c.numero().valeur().toLowerCase(Locale.ROOT).startsWith(recherche.toLowerCase(Locale.ROOT))
                        || normaliser(c.libelle()).contains(normalise))
                .limit(LIMITE_RECHERCHE).toList();
        return new ResultatRecherche(trouves, ecritures.rechercher(dossierId,
                new EcritureRepository.Filtre(null, null, null, null, null, recherche, LIMITE_RECHERCHE)));
    }

    private static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
