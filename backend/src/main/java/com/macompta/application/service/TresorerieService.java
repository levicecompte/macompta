package com.macompta.application.service;

import com.macompta.application.port.in.TresorerieUseCase;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.TresorerieRepository;
import com.macompta.domain.exception.RegleMetierException;

import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.PrevisionTresorerie;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

public class TresorerieService implements TresorerieUseCase {

    private static final int HORIZON_MAX = 36;

    private final TresorerieRepository previsions;
    private final EcritureRepository ecritures;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public TresorerieService(TresorerieRepository previsions, EcritureRepository ecritures,
                             DossierRepository dossiers, Clock horloge) {
        this.previsions = Objects.requireNonNull(previsions);
        this.ecritures = Objects.requireNonNull(ecritures);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public PlanTresorerie plan(UUID dossierId, LocalDate debut, int nombreMois, boolean inclureBrouillard) {
        chargeur.dossier(dossierId);
        if (nombreMois < 1 || nombreMois > HORIZON_MAX) {
            throw new RegleMetierException("Horizon du plan de trésorerie : de 1 à " + HORIZON_MAX + " mois");
        }
        LocalDate premierMois = (debut == null ? LocalDate.now(horloge) : debut).withDayOfMonth(1);
        LocalDate finHorizon = premierMois.plusMonths(nombreMois).minusDays(1);
        Set<StatutEcriture> statuts = CritereLignes.statuts(inclureBrouillard, inclureBrouillard);

        Map<String, List<LigneComptable>> parCompte = ecritures.lignes(dossierId,
                        CritereLignes.periode(null, premierMois.minusDays(1), statuts).surRacine("5")).stream()
                .filter(l -> l.numeroCompte().categorie().estTresorerie())
                .collect(Collectors.groupingBy(LigneComptable::compte, TreeMap::new, Collectors.toList()));
        List<SoldeTresorerie> soldes = new ArrayList<>();
        parCompte.forEach((compte, lignes) -> soldes.add(new SoldeTresorerie(compte, lignes.getFirst().libelleCompte(),
                Montants.somme(lignes, LigneComptable::solde))));
        BigDecimal soldeInitial = Montants.somme(soldes, SoldeTresorerie::solde);

        List<Flux> flux = new ArrayList<>();
        ajouterEcheances(flux, dossierId, "41", Origine.CLIENTS, statuts, premierMois, finHorizon, false);
        ajouterEcheances(flux, dossierId, "40", Origine.FOURNISSEURS, statuts, premierMois, finHorizon, false);
        ajouterEcheances(flux, dossierId, "16", Origine.EMPRUNTS, statuts, premierMois, finHorizon, true);
        for (PrevisionTresorerie p : previsions.toutes(dossierId)) {
            if (!p.mois().isBefore(premierMois) && !p.mois().isAfter(finHorizon)) {
                flux.add(new Flux(Origine.PREVISIONS, null, p.libelle(), p.mois(), p.montant(), false));
            }
        }
        flux.sort(Comparator.comparing(Flux::date));

        List<Mois> mois = new ArrayList<>();
        BigDecimal solde = soldeInitial;
        for (int i = 0; i < nombreMois; i++) {
            LocalDate m = premierMois.plusMonths(i);
            LocalDate finMois = m.plusMonths(1).minusDays(1);
            boolean premier = i == 0;
            List<Flux> duMois = flux.stream()
                    .filter(f -> (premier || !f.date().isBefore(m)) && !f.date().isAfter(finMois)).toList();
            BigDecimal clients = total(duMois, Origine.CLIENTS);
            BigDecimal fournisseurs = total(duMois, Origine.FOURNISSEURS);
            BigDecimal emprunts = total(duMois, Origine.EMPRUNTS);
            BigDecimal prevues = total(duMois, Origine.PREVISIONS);
            BigDecimal soldeFinal = solde.add(clients).add(fournisseurs).add(emprunts).add(prevues);
            mois.add(new Mois(m, solde, clients, fournisseurs, emprunts, prevues, soldeFinal, duMois));
            solde = soldeFinal;
        }
        return new PlanTresorerie(premierMois, soldeInitial, soldes, mois);
    }

    /**
     * Lignes non lettrées des comptes de la racine : le flux attendu est leur solde (une
     * créance client débitrice rentre, une dette fournisseur ou d'emprunt créditrice sort).
     */
    private void ajouterEcheances(List<Flux> flux, UUID dossierId, String racine, Origine origine, Set<StatutEcriture> statuts,
                                  LocalDate premierMois, LocalDate finHorizon, boolean echeanceObligatoire) {
        CritereLignes critere = CritereLignes.periode(null, null, statuts).surRacine(racine).nonLettrees();
        for (LigneComptable l : ecritures.lignes(dossierId, critere)) {
            if (echeanceObligatoire && l.echeance() == null) {
                continue;
            }
            LocalDate date = l.echeance() != null ? l.echeance() : l.date();
            if (date.isAfter(finHorizon) || (echeanceObligatoire && date.isBefore(premierMois))) {
                continue;
            }
            flux.add(new Flux(origine, l.compte(), l.libelleAffiche(), date, l.solde(), date.isBefore(premierMois)));
        }
    }

    private static BigDecimal total(List<Flux> flux, Origine origine) {
        return flux.stream().filter(f -> f.origine() == origine).map(Flux::montant).reduce(Montants.ZERO, BigDecimal::add);
    }

    @Override
    public List<PrevisionTresorerie> previsions(UUID dossierId) {
        chargeur.dossier(dossierId);
        return previsions.toutes(dossierId);
    }

    @Override
    public PrevisionTresorerie enregistrerPrevision(UUID dossierId, PrevisionTresorerie prevision) {
        chargeur.dossier(dossierId);
        previsions.enregistrer(dossierId, prevision);
        return prevision;
    }

    @Override
    public void supprimerPrevision(UUID dossierId, UUID previsionId) {
        chargeur.dossier(dossierId);
        previsions.supprimer(dossierId, previsionId);
    }

    @Override
    public void reinitialiser(UUID dossierId) {
        chargeur.dossier(dossierId);
        previsions.supprimerToutes(dossierId);
    }
}
