package com.macompta.application.service;

import com.macompta.application.port.in.EtatsUseCase.FactureEnRetard;
import com.macompta.application.port.in.EtatsUseCase.Relance;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.etat.Etat;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.FicheTiers;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.Societe;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/** Éditions de tiers : échéancier, balance âgée, encours, relances et pénalités (ETA-09 à ETA-12). */
final class EtatsTiers {

    private static final BigDecimal JOURS_PAR_AN_ET_POURCENT = new BigDecimal("36500");

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;

    EtatsTiers(EcritureRepository ecritures, CompteRepository comptes) {
        this.ecritures = ecritures;
        this.comptes = comptes;
    }

    private static LocalDate echeanceDe(LigneComptable l) {
        return l.echeance() != null ? l.echeance() : l.date();
    }

    private static long joursDeRetard(LocalDate echeance, LocalDate reference) {
        return ChronoUnit.DAYS.between(echeance, reference);
    }

    private List<LigneComptable> nonLettrees(ContexteEtat x, String racine) {
        CritereLignes base = x.lignesExercice(racine);
        return ecritures.lignes(x.dossier().id(), new CritereLignes(base.du(), base.au(), base.statuts(), base.journal(),
                base.racine(), base.compte(), false, null, null));
    }

    private Map<String, Compte> plan(UUID dossierId) {
        return comptes.tousParNumero(dossierId).stream()
                .collect(Collectors.toMap(c -> c.numero().valeur(), c -> c, (a, b) -> a, HashMap::new));
    }

    private static String racineTiers(ContexteEtat x, String parDefaut) {
        String racine = x.critere().racine();
        return racine == null ? parDefaut : racine;
    }

    // --- Échéancier ---------------------------------------------------------------------------

    Etat echeancier(ContexteEtat x) {
        String racine = x.critere().racine();
        List<LigneComptable> lignes = new ArrayList<>();
        for (String r : racine != null ? List.of(racine) : List.of("40", "41")) {
            lignes.addAll(nonLettrees(x, r));
        }
        lignes.sort(Comparator.comparing(EtatsTiers::echeanceDe).thenComparing(LigneComptable::compte));
        Tableau t = new Tableau("echeancier", "Échéancier des tiers")
                .date("echeance", "Échéance").texte("compte", "Compte").texte("tiers", "Tiers").texte("piece", "Pièce")
                .texte("libelle", "Libellé").montant("debit", "Débit").montant("credit", "Crédit")
                .entier("retard", "Retard (j)");
        BigDecimal debit = Montants.ZERO;
        BigDecimal credit = Montants.ZERO;
        for (LigneComptable l : lignes) {
            long retard = joursDeRetard(echeanceDe(l), x.reference());
            t.ligne(echeanceDe(l), l.compte(), l.libelleCompte(), l.piece(), l.libelleAffiche(), l.debit(), l.credit(),
                    retard > 0 ? (Object) (int) retard : null);
            debit = debit.add(l.debit());
            credit = credit.add(l.credit());
        }
        t.total(null, null, null, null, "Total", debit, credit);
        t.note("Lignes de tiers non lettrées ; retard calculé au " + Dates.fr(x.reference()) + ".");
        return t.construire(x.societe(), "Au " + Dates.fr(x.reference()) + " — " + x.natureEcritures());
    }

    // --- Balance âgée -------------------------------------------------------------------------

    Etat balanceAgee(ContexteEtat x) {
        String racine = racineTiers(x, "41");
        boolean fournisseurs = racine.startsWith("40");
        Map<String, BigDecimal[]> parCompte = new TreeMap<>();
        Map<String, String> libelles = new HashMap<>();
        for (LigneComptable l : nonLettrees(x, racine)) {
            BigDecimal montant = fournisseurs ? l.solde().negate() : l.solde();
            long retard = joursDeRetard(echeanceDe(l), x.reference());
            int tranche = retard <= 0 ? 0 : retard <= 30 ? 1 : retard <= 60 ? 2 : retard <= 90 ? 3 : 4;
            BigDecimal[] cumul = parCompte.computeIfAbsent(l.compte(), k -> zeros(5));
            cumul[tranche] = cumul[tranche].add(montant);
            libelles.put(l.compte(), l.libelleCompte());
        }
        Tableau t = new Tableau("balance-agee", fournisseurs ? "Balance âgée des fournisseurs" : "Balance âgée des clients")
                .texte("compte", "Compte").texte("tiers", "Tiers").montant("total", "Total")
                .montant("nonEchu", "Non échu").montant("t1", "1 à 30 j").montant("t2", "31 à 60 j")
                .montant("t3", "61 à 90 j").montant("t4", "Plus de 90 j");
        BigDecimal[] totaux = zeros(5);
        for (Map.Entry<String, BigDecimal[]> entree : parCompte.entrySet()) {
            BigDecimal[] c = entree.getValue();
            t.ligne(entree.getKey(), libelles.get(entree.getKey()), somme(c), c[0], c[1], c[2], c[3], c[4]);
            for (int i = 0; i < 5; i++) {
                totaux[i] = totaux[i].add(c[i]);
            }
        }
        t.total("Total", null, somme(totaux), totaux[0], totaux[1], totaux[2], totaux[3], totaux[4]);
        t.note("Retard mesuré à partir de l'échéance au " + Dates.fr(x.reference()) + "."
                + (fournisseurs ? " Montants dus aux fournisseurs en positif." : ""));
        return t.construire(x.societe(), "Au " + Dates.fr(x.reference()) + " — " + x.natureEcritures());
    }

    private static BigDecimal[] zeros(int n) {
        BigDecimal[] valeurs = new BigDecimal[n];
        java.util.Arrays.fill(valeurs, Montants.ZERO);
        return valeurs;
    }

    private static BigDecimal somme(BigDecimal[] valeurs) {
        return java.util.Arrays.stream(valeurs).reduce(Montants.ZERO, BigDecimal::add);
    }

    // --- Encours ------------------------------------------------------------------------------

    Etat encours(ContexteEtat x) {
        String racine = racineTiers(x, "41");
        Map<String, Compte> plan = plan(x.dossier().id());
        Map<String, BigDecimal> soldes = new TreeMap<>();
        Map<String, String> libelles = new HashMap<>();
        for (LigneComptable l : ecritures.lignes(x.dossier().id(), x.lignesExercice(racine))) {
            soldes.merge(l.compte(), l.solde(), BigDecimal::add);
            libelles.put(l.compte(), l.libelleCompte());
        }
        Tableau t = new Tableau("encours", "Encours des tiers")
                .texte("compte", "Compte").texte("tiers", "Tiers").montant("solde", "Solde")
                .montant("autorise", "Encours autorisé").montant("depassement", "Dépassement");
        BigDecimal total = Montants.ZERO;
        BigDecimal depassements = Montants.ZERO;
        for (Map.Entry<String, BigDecimal> entree : soldes.entrySet()) {
            if (entree.getValue().signum() == 0) {
                continue;
            }
            Compte compte = plan.get(entree.getKey());
            BigDecimal autorise = compte != null && compte.tiers() != null ? compte.tiers().encoursAutorise() : null;
            BigDecimal depassement = autorise != null && autorise.signum() > 0 && entree.getValue().compareTo(autorise) > 0
                    ? entree.getValue().subtract(autorise) : null;
            t.ligne(entree.getKey(), libelles.get(entree.getKey()), entree.getValue(), autorise, depassement);
            total = total.add(entree.getValue());
            if (depassement != null) {
                depassements = depassements.add(depassement);
            }
        }
        t.total("Total", null, total, null, depassements.signum() == 0 ? null : depassements);
        return t.construire(x.societe(), "Au " + Dates.fr(x.reference()) + " — " + x.natureEcritures());
    }

    // --- Pénalités de retard (ETA-10) ------------------------------------------------------------

    private record Facture(String compte, String tiers, String piece, LocalDate date, LocalDate echeance,
                           String libelle, BigDecimal montant) {
    }

    /** Créances échues non lettrées, regroupées par compte et pièce. */
    private List<Facture> facturesEchues(ContexteEtat x) {
        String racine = racineTiers(x, "41");
        Map<String, Facture> factures = new LinkedHashMap<>();
        for (LigneComptable l : nonLettrees(x, racine)) {
            String cle = l.compte() + "|" + (l.piece() != null ? l.piece() : l.ligneId());
            Facture existante = factures.get(cle);
            LocalDate echeance = echeanceDe(l);
            if (existante == null) {
                factures.put(cle, new Facture(l.compte(), l.libelleCompte(), l.piece(), l.date(), echeance,
                        l.libelleAffiche(), l.solde()));
            } else {
                factures.put(cle, new Facture(existante.compte(), existante.tiers(), existante.piece(),
                        existante.date().isBefore(l.date()) ? existante.date() : l.date(),
                        existante.echeance().isBefore(echeance) ? existante.echeance() : echeance,
                        existante.libelle(), existante.montant().add(l.solde())));
            }
        }
        return factures.values().stream()
                .filter(f -> f.montant().signum() > 0 && f.echeance().isBefore(x.reference()))
                .sorted(Comparator.comparing(Facture::compte).thenComparing(Facture::echeance))
                .toList();
    }

    Etat penalites(ContexteEtat x) {
        BigDecimal taux = x.dossier().comptabilite().tauxPenalites();
        BigDecimal indemnite = x.dossier().comptabilite().indemniteRecouvrement();
        Tableau t = new Tableau("penalites", "Pénalités de retard")
                .texte("compte", "Compte").texte("tiers", "Client").texte("piece", "Pièce").date("echeance", "Échéance")
                .montant("montant", "Montant dû").entier("jours", "Jours").montant("penalites", "Pénalités")
                .montant("indemnite", "Indemnité").montant("total", "Total à réclamer");
        BigDecimal montants = Montants.ZERO;
        BigDecimal penalites = Montants.ZERO;
        BigDecimal indemnites = Montants.ZERO;
        for (Facture f : facturesEchues(x)) {
            long jours = joursDeRetard(f.echeance(), x.reference());
            BigDecimal pena = Montants.arrondi(f.montant().multiply(taux).multiply(BigDecimal.valueOf(jours))
                    .divide(JOURS_PAR_AN_ET_POURCENT, 4, RoundingMode.HALF_UP));
            t.ligne(f.compte(), f.tiers(), f.piece(), f.echeance(), f.montant(), (int) jours, pena, indemnite,
                    pena.add(indemnite));
            montants = montants.add(f.montant());
            penalites = penalites.add(pena);
            indemnites = indemnites.add(indemnite);
        }
        t.total("Total", null, null, null, montants, null, penalites, indemnites, penalites.add(indemnites));
        t.note("Pénalités au taux annuel de " + taux.stripTrailingZeros().toPlainString()
                + " % calculées au jour près jusqu'au " + Dates.fr(x.reference())
                + ", indemnité forfaitaire de recouvrement de " + indemnite.toPlainString() + " € par facture échue.");
        return t.construire(x.societe(), "Au " + Dates.fr(x.reference()) + " — " + x.natureEcritures());
    }

    // --- Lettres de relance (ETA-09) -----------------------------------------------------------

    List<Relance> relances(ContexteEtat x, int niveau) {
        if (niveau < 1 || niveau > 3) {
            throw new RegleMetierException("Niveau de relance : 1 (rappel), 2 (relance) ou 3 (mise en demeure)");
        }
        Dossier dossier = x.dossier();
        Societe societe = dossier.societe();
        if (!societe.mentionsLegalesCompletes()) {
            throw new RegleMetierException("Les lettres de relance exigent la forme juridique, le capital et le RCS "
                    + "de la société : complétez-les dans les paramètres du dossier");
        }
        Map<String, Compte> plan = plan(dossier.id());
        Map<String, List<Facture>> parCompte = facturesEchues(x).stream()
                .collect(Collectors.groupingBy(Facture::compte, TreeMap::new, Collectors.toList()));
        String mentions = societe.raisonSociale() + " — " + societe.formeJuridique() + " au capital de "
                + societe.capital().stripTrailingZeros().toPlainString() + " € — RCS " + societe.rcs()
                + (societe.siret() != null ? " — SIRET " + societe.siret() : "");
        List<Relance> relances = new ArrayList<>();
        for (Map.Entry<String, List<Facture>> entree : parCompte.entrySet()) {
            Compte compte = plan.get(entree.getKey());
            FicheTiers fiche = compte == null ? null : compte.tiers();
            if (fiche != null && !fiche.relanceAutorisee()) {
                continue;
            }
            List<FactureEnRetard> factures = entree.getValue().stream()
                    .map(f -> new FactureEnRetard(f.piece(), f.date(), f.echeance(), f.libelle(), f.montant(),
                            joursDeRetard(f.echeance(), x.reference())))
                    .toList();
            BigDecimal total = Montants.somme(factures, FactureEnRetard::montant);
            relances.add(new Relance(entree.getKey(), entree.getValue().getFirst().tiers(), adresse(fiche), niveau,
                    objet(niveau), corps(niveau, dossier), factures, total, societe.raisonSociale(), mentions));
        }
        return relances;
    }

    private static String adresse(FicheTiers fiche) {
        if (fiche == null) {
            return null;
        }
        List<String> morceaux = new ArrayList<>();
        if (fiche.adresse() != null) {
            morceaux.add(fiche.adresse());
        }
        String ville = ((fiche.codePostal() == null ? "" : fiche.codePostal() + " ") + (fiche.ville() == null ? "" : fiche.ville())).strip();
        if (!ville.isEmpty()) {
            morceaux.add(ville);
        }
        return morceaux.isEmpty() ? null : String.join("\n", morceaux);
    }

    private static String objet(int niveau) {
        return switch (niveau) {
            case 1 -> "Rappel de paiement";
            case 2 -> "Relance : factures restées impayées";
            default -> "Mise en demeure de payer";
        };
    }

    private static String corps(int niveau, Dossier dossier) {
        String taux = dossier.comptabilite().tauxPenalites().stripTrailingZeros().toPlainString();
        String indemnite = dossier.comptabilite().indemniteRecouvrement().toPlainString();
        return switch (niveau) {
            case 1 -> "Madame, Monsieur,\n\nSauf erreur ou omission de notre part, les factures ci-dessous, échues à ce jour, "
                    + "n'ont pas encore été réglées. Nous vous remercions de bien vouloir procéder à leur règlement dans les "
                    + "meilleurs délais.\n\nSi votre paiement est intervenu entre-temps, nous vous prions de ne pas tenir "
                    + "compte de ce courrier.";
            case 2 -> "Madame, Monsieur,\n\nMalgré notre précédent rappel, les factures ci-dessous demeurent impayées. "
                    + "Nous vous demandons de régulariser votre situation par retour de courrier.\n\nÀ défaut, des pénalités "
                    + "de retard au taux annuel de " + taux + " % ainsi que l'indemnité forfaitaire de recouvrement de "
                    + indemnite + " € par facture seront exigibles de plein droit.";
            default -> "Madame, Monsieur,\n\nLes factures ci-dessous, échues et restées impayées malgré nos relances, "
                    + "nous conduisent à vous mettre en demeure de nous en régler le montant sous huit jours à réception "
                    + "de la présente.\n\nPassé ce délai, nous engagerons sans autre avis les procédures de recouvrement, "
                    + "les pénalités de retard au taux annuel de " + taux + " % et l'indemnité forfaitaire de "
                    + indemnite + " € par facture restant à votre charge.";
        };
    }
}
