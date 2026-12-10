package com.macompta.application.service;

import com.macompta.application.port.out.BalanceReader;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.etat.Etat;
import com.macompta.domain.model.LigneBalance;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * États financiers simplifiés (ETA-13 à ETA-15) : bilan, compte de résultat, soldes
 * intermédiaires de gestion et statistiques mensuelles. Ils se déduisent de la balance du
 * plan comptable général, sans paramétrage de postes.
 */
final class EtatsFinanciers {

    private final EcritureRepository ecritures;
    private final BalanceReader balances;

    EtatsFinanciers(EcritureRepository ecritures, BalanceReader balances) {
        this.ecritures = ecritures;
        this.balances = balances;
    }

    /** Soldes (débit positif) des comptes, interrogeables par racine. */
    private static final class Soldes {

        private final Map<String, BigDecimal> parCompte;

        Soldes(Map<String, BigDecimal> parCompte) {
            this.parCompte = parCompte;
        }

        private static boolean correspond(String compte, String[] racines) {
            for (String racine : racines) {
                if (compte.startsWith(racine)) {
                    return true;
                }
            }
            return false;
        }

        BigDecimal solde(String... racines) {
            return parCompte.entrySet().stream().filter(e -> correspond(e.getKey(), racines))
                    .map(Map.Entry::getValue).reduce(Montants.ZERO, BigDecimal::add);
        }

        BigDecimal charge(String... racines) {
            return solde(racines);
        }

        BigDecimal produit(String... racines) {
            return solde(racines).negate();
        }

        /** Somme des comptes de solde débiteur. */
        BigDecimal debiteurs(String... racines) {
            return parCompte.entrySet().stream().filter(e -> correspond(e.getKey(), racines))
                    .map(Map.Entry::getValue).filter(v -> v.signum() > 0).reduce(Montants.ZERO, BigDecimal::add);
        }

        /** Somme des comptes de solde créditeur, en positif. */
        BigDecimal crediteurs(String... racines) {
            return parCompte.entrySet().stream().filter(e -> correspond(e.getKey(), racines))
                    .map(Map.Entry::getValue).filter(v -> v.signum() < 0).map(BigDecimal::negate)
                    .reduce(Montants.ZERO, BigDecimal::add);
        }
    }

    private Soldes soldes(UUID dossierId, LocalDate du, LocalDate au, Set<StatutEcriture> statuts) {
        Map<String, BigDecimal> parCompte = new TreeMap<>();
        for (LigneBalance l : balances.calculer(dossierId, CritereLignes.periode(du, au, statuts)).lignes()) {
            parCompte.put(l.compte().valeur(), l.solde());
        }
        return new Soldes(parCompte);
    }

    private record Rang(String libelle, Etat.Style style, BigDecimal valeur) {

        static Rang titre(String libelle) {
            return new Rang(libelle, Etat.Style.TITRE, null);
        }

        static Rang ligne(String libelle, BigDecimal valeur) {
            return new Rang(libelle, Etat.Style.NORMAL, valeur);
        }

        static Rang sousTotal(String libelle, BigDecimal valeur) {
            return new Rang(libelle, Etat.Style.SOUS_TOTAL, valeur);
        }

        static Rang total(String libelle, BigDecimal valeur) {
            return new Rang(libelle, Etat.Style.TOTAL, valeur);
        }
    }

    // --- Bilan ---------------------------------------------------------------------------------

    private record Poste(String libelle, BigDecimal brut, BigDecimal amortissements) {

        BigDecimal net() {
            return brut.subtract(amortissements);
        }
    }

    private static List<Poste> actif(Soldes s) {
        BigDecimal zero = Montants.ZERO;
        return List.of(
                new Poste("Immobilisations", s.solde("20", "21", "22", "23", "25", "26", "27"), s.produit("28", "29")),
                new Poste("Stocks et en-cours", s.solde("3").subtract(s.solde("39")), s.produit("39")),
                new Poste("Avances et acomptes versés, fournisseurs débiteurs", s.debiteurs("40"), zero),
                new Poste("Clients et comptes rattachés", s.debiteurs("41"), s.produit("491")),
                new Poste("Autres créances", s.debiteurs("42", "43", "44", "45", "46", "47"),
                        s.produit("495", "496", "497", "498")),
                new Poste("Valeurs mobilières de placement", s.solde("50"), s.produit("59")),
                new Poste("Disponibilités", s.debiteurs("51", "53", "54", "58"), zero),
                new Poste("Charges constatées d'avance et à répartir", s.debiteurs("481", "486", "488"), zero));
    }

    private static List<Poste> passif(Soldes s) {
        BigDecimal zero = Montants.ZERO;
        return List.of(
                new Poste("Capital et primes", s.solde("10").negate(), zero),
                new Poste("Réserves et report à nouveau", s.solde("11").negate(), zero),
                new Poste("Résultat de l'exercice", s.solde("12").negate().subtract(s.solde("6", "7")), zero),
                new Poste("Subventions d'investissement et provisions réglementées", s.solde("13", "14").negate(), zero),
                new Poste("Provisions pour risques et charges", s.solde("15").negate(), zero),
                new Poste("Emprunts et dettes financières", s.solde("16", "17", "18").negate().add(s.crediteurs("51")), zero),
                new Poste("Fournisseurs et comptes rattachés", s.crediteurs("40"), zero),
                new Poste("Clients créditeurs, avances et acomptes reçus", s.crediteurs("41"), zero),
                new Poste("Dettes fiscales et sociales", s.crediteurs("42", "43", "44"), zero),
                new Poste("Autres dettes", s.crediteurs("45", "46", "47"), zero),
                new Poste("Produits constatés d'avance", s.crediteurs("487"), zero));
    }

    Etat bilan(ContexteEtat x) {
        UUID id = x.dossier().id();
        boolean comparatif = x.critere().comparatif();
        LocalDate debut = x.exercice().debut();
        Soldes courant = soldes(id, debut, x.au(), x.statuts());
        Soldes precedent = comparatif ? soldes(id, debut.minusYears(1), x.au().minusYears(1), x.statuts()) : null;

        Tableau t = new Tableau("bilan", "Bilan")
                .texte("libelle", "Poste").montant("brut", "Brut").montant("amortissements", "Amort. et dépréciations")
                .montant("net", "Net");
        if (comparatif) {
            t.montant("precedent", "Net N-1");
        }
        BigDecimal totalActif = ecrireBilan(t, "ACTIF", actif(courant), precedent == null ? null : actif(precedent), true);
        BigDecimal totalPassif = ecrireBilan(t, "PASSIF", passif(courant), precedent == null ? null : passif(precedent), false);
        if (totalActif.compareTo(totalPassif) != 0) {
            t.note("Attention : l'actif et le passif diffèrent de " + totalActif.subtract(totalPassif).abs().toPlainString()
                    + " (comptes hors plan de bilan, ou écritures déséquilibrées).");
        }
        t.note("Bilan simplifié établi d'après la balance du plan comptable général, du "
                + Dates.fr(debut) + " au " + Dates.fr(x.au()) + ".");
        return t.construire(x.societe(), "Au " + Dates.fr(x.au()) + " — " + x.natureEcritures());
    }

    private static BigDecimal ecrireBilan(Tableau t, String titre, List<Poste> postes, List<Poste> precedents, boolean actif) {
        t.titre(titre);
        BigDecimal total = Montants.ZERO;
        BigDecimal totalPrecedent = Montants.ZERO;
        for (int i = 0; i < postes.size(); i++) {
            Poste p = postes.get(i);
            total = total.add(p.net());
            Object[] cellules = new Object[precedents == null ? 4 : 5];
            cellules[0] = p.libelle();
            cellules[1] = actif ? p.brut() : null;
            cellules[2] = actif ? p.amortissements() : null;
            cellules[3] = p.net();
            if (precedents != null) {
                cellules[4] = precedents.get(i).net();
                totalPrecedent = totalPrecedent.add(precedents.get(i).net());
            }
            t.ligne(cellules);
        }
        Object[] ligneTotal = new Object[precedents == null ? 4 : 5];
        ligneTotal[0] = "TOTAL " + titre;
        ligneTotal[1] = actif ? Montants.somme(postes, Poste::brut) : null;
        ligneTotal[2] = actif ? Montants.somme(postes, Poste::amortissements) : null;
        ligneTotal[3] = total;
        if (precedents != null) {
            ligneTotal[4] = totalPrecedent;
        }
        t.total(ligneTotal);
        return total;
    }

    // --- Compte de résultat et SIG -------------------------------------------------------------

    private Etat deuxColonnes(ContexteEtat x, String code, String titre, java.util.function.Function<Soldes, List<Rang>> rangs) {
        UUID id = x.dossier().id();
        boolean comparatif = x.critere().comparatif();
        Soldes courant = soldes(id, x.du(), x.au(), x.statuts());
        List<Rang> n = rangs.apply(courant);
        List<Rang> precedent = comparatif
                ? rangs.apply(soldes(id, x.du().minusYears(1), x.au().minusYears(1), x.statuts())) : null;
        Tableau t = new Tableau(code, titre).texte("libelle", "Libellé").montant("n", "Exercice");
        if (comparatif) {
            t.montant("precedent", "N-1");
        }
        for (int i = 0; i < n.size(); i++) {
            Rang r = n.get(i);
            Object[] cellules = comparatif
                    ? new Object[]{r.libelle(), r.valeur(), precedent.get(i).valeur()}
                    : new Object[]{r.libelle(), r.valeur()};
            t.ajouter(r.style(), cellules);
        }
        BigDecimal resultat = courant.produit("7").subtract(courant.charge("6"));
        BigDecimal calcule = n.getLast().valeur();
        if (resultat.compareTo(calcule) != 0) {
            t.note("Attention : des comptes de gestion hors plan standard représentent "
                    + resultat.subtract(calcule).toPlainString() + " de résultat non ventilé dans cet état.");
        }
        return t.construire(x.societe(), x.periode());
    }

    Etat compteDeResultat(ContexteEtat x) {
        return deuxColonnes(x, "resultat", "Compte de résultat", EtatsFinanciers::lignesResultat);
    }

    private static List<Rang> lignesResultat(Soldes s) {
        BigDecimal ventesMarchandises = s.produit("707", "7097");
        BigDecimal productionVendue = s.produit("70", "73").subtract(ventesMarchandises);
        BigDecimal achatsMarchandises = s.charge("607", "6037", "6097");
        BigDecimal produitsExploitation = ventesMarchandises.add(productionVendue).add(s.produit("71", "72"))
                .add(s.produit("74")).add(s.produit("781", "791")).add(s.produit("75"));
        BigDecimal chargesExploitation = s.charge("60")
                .add(s.charge("61", "62")).add(s.charge("63")).add(s.charge("64")).add(s.charge("681")).add(s.charge("65"));
        BigDecimal resultatExploitation = produitsExploitation.subtract(chargesExploitation);
        BigDecimal resultatFinancier = s.produit("76", "786", "796").subtract(s.charge("66", "686"));
        BigDecimal resultatCourant = resultatExploitation.add(resultatFinancier);
        BigDecimal resultatExceptionnel = s.produit("77", "787", "797").subtract(s.charge("67", "687"));
        BigDecimal impots = s.charge("69");

        List<Rang> r = new ArrayList<>();
        r.add(Rang.titre("Produits d'exploitation"));
        r.add(Rang.ligne("Ventes de marchandises", ventesMarchandises));
        r.add(Rang.ligne("Production vendue (biens et services)", productionVendue));
        r.add(Rang.ligne("Production stockée et immobilisée", s.produit("71", "72")));
        r.add(Rang.ligne("Subventions d'exploitation", s.produit("74")));
        r.add(Rang.ligne("Reprises sur amortissements, provisions et transferts de charges", s.produit("781", "791")));
        r.add(Rang.ligne("Autres produits", s.produit("75")));
        r.add(Rang.sousTotal("Total des produits d'exploitation", produitsExploitation));
        r.add(Rang.titre("Charges d'exploitation"));
        r.add(Rang.ligne("Achats de marchandises", achatsMarchandises));
        r.add(Rang.ligne("Achats de matières, approvisionnements et variations de stocks",
                s.charge("60").subtract(achatsMarchandises)));
        r.add(Rang.ligne("Services extérieurs", s.charge("61", "62")));
        r.add(Rang.ligne("Impôts, taxes et versements assimilés", s.charge("63")));
        r.add(Rang.ligne("Salaires, traitements et charges sociales", s.charge("64")));
        r.add(Rang.ligne("Dotations aux amortissements et provisions", s.charge("681")));
        r.add(Rang.ligne("Autres charges", s.charge("65")));
        r.add(Rang.sousTotal("Total des charges d'exploitation", chargesExploitation));
        r.add(Rang.total("RÉSULTAT D'EXPLOITATION", resultatExploitation));
        r.add(Rang.ligne("Produits financiers", s.produit("76", "786", "796")));
        r.add(Rang.ligne("Charges financières", s.charge("66", "686")));
        r.add(Rang.sousTotal("Résultat financier", resultatFinancier));
        r.add(Rang.total("RÉSULTAT COURANT AVANT IMPÔTS", resultatCourant));
        r.add(Rang.ligne("Produits exceptionnels", s.produit("77", "787", "797")));
        r.add(Rang.ligne("Charges exceptionnelles", s.charge("67", "687")));
        r.add(Rang.sousTotal("Résultat exceptionnel", resultatExceptionnel));
        r.add(Rang.ligne("Participation des salariés et impôts sur les bénéfices", impots));
        r.add(Rang.total("RÉSULTAT DE L'EXERCICE", resultatCourant.add(resultatExceptionnel).subtract(impots)));
        return r;
    }

    Etat soldesIntermediaires(ContexteEtat x) {
        return deuxColonnes(x, "sig", "Soldes intermédiaires de gestion", EtatsFinanciers::lignesSig);
    }

    private static List<Rang> lignesSig(Soldes s) {
        BigDecimal ventes = s.produit("707", "7097");
        BigDecimal coutAchat = s.charge("607", "6037", "6097");
        BigDecimal margeCommerciale = ventes.subtract(coutAchat);
        BigDecimal productionVendue = s.produit("70", "73").subtract(ventes);
        BigDecimal production = productionVendue.add(s.produit("71")).add(s.produit("72"));
        BigDecimal consommations = s.charge("60").subtract(coutAchat).add(s.charge("61", "62"));
        BigDecimal valeurAjoutee = margeCommerciale.add(production).subtract(consommations);
        BigDecimal ebe = valeurAjoutee.add(s.produit("74")).subtract(s.charge("63")).subtract(s.charge("64"));
        BigDecimal resultatExploitation = ebe.add(s.produit("781", "791")).add(s.produit("75"))
                .subtract(s.charge("681")).subtract(s.charge("65"));
        BigDecimal resultatFinancier = s.produit("76", "786", "796").subtract(s.charge("66", "686"));
        BigDecimal resultatCourant = resultatExploitation.add(resultatFinancier);
        BigDecimal resultatExceptionnel = s.produit("77", "787", "797").subtract(s.charge("67", "687"));

        List<Rang> r = new ArrayList<>();
        r.add(Rang.ligne("Ventes de marchandises", ventes));
        r.add(Rang.ligne("Coût d'achat des marchandises vendues", coutAchat));
        r.add(Rang.total("MARGE COMMERCIALE", margeCommerciale));
        r.add(Rang.ligne("Production vendue", productionVendue));
        r.add(Rang.ligne("Production stockée", s.produit("71")));
        r.add(Rang.ligne("Production immobilisée", s.produit("72")));
        r.add(Rang.total("PRODUCTION DE L'EXERCICE", production));
        r.add(Rang.ligne("Consommations en provenance de tiers", consommations));
        r.add(Rang.total("VALEUR AJOUTÉE", valeurAjoutee));
        r.add(Rang.ligne("Subventions d'exploitation", s.produit("74")));
        r.add(Rang.ligne("Impôts, taxes et versements assimilés", s.charge("63")));
        r.add(Rang.ligne("Charges de personnel", s.charge("64")));
        r.add(Rang.total("EXCÉDENT BRUT D'EXPLOITATION", ebe));
        r.add(Rang.ligne("Reprises et transferts de charges d'exploitation", s.produit("781", "791")));
        r.add(Rang.ligne("Autres produits", s.produit("75")));
        r.add(Rang.ligne("Dotations aux amortissements et provisions", s.charge("681")));
        r.add(Rang.ligne("Autres charges", s.charge("65")));
        r.add(Rang.total("RÉSULTAT D'EXPLOITATION", resultatExploitation));
        r.add(Rang.sousTotal("Résultat financier", resultatFinancier));
        r.add(Rang.total("RÉSULTAT COURANT AVANT IMPÔTS", resultatCourant));
        r.add(Rang.sousTotal("Résultat exceptionnel", resultatExceptionnel));
        r.add(Rang.ligne("Participation des salariés et impôts sur les bénéfices", s.charge("69")));
        r.add(Rang.total("RÉSULTAT DE L'EXERCICE", resultatCourant.add(resultatExceptionnel).subtract(s.charge("69"))));
        return r;
    }

    // --- Statistiques mensuelles -----------------------------------------------------------------

    Etat statistiques(ContexteEtat x) {
        LocalDate debutLecture = x.exercice().contient(x.du()) ? x.exercice().debut() : x.du();
        List<LigneComptable> lignes = ecritures.lignes(x.dossier().id(), x.lignes(debutLecture, x.au()));
        Map<YearMonth, List<LigneComptable>> parMois = lignes.stream()
                .filter(l -> !l.date().isBefore(x.du()))
                .collect(Collectors.groupingBy(l -> YearMonth.from(l.date()), TreeMap::new, Collectors.toList()));
        BigDecimal tresorerie = lignes.stream().filter(l -> l.date().isBefore(x.du()))
                .filter(l -> l.numeroCompte().categorie().estTresorerie())
                .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);

        Tableau t = new Tableau("statistiques", "Statistiques mensuelles")
                .texte("mois", "Mois").montant("produits", "Produits").montant("charges", "Charges")
                .montant("resultat", "Résultat").montant("tresorerie", "Trésorerie en fin de mois");
        BigDecimal totalProduits = Montants.ZERO;
        BigDecimal totalCharges = Montants.ZERO;
        for (YearMonth mois = YearMonth.from(x.du()); !mois.isAfter(YearMonth.from(x.au())); mois = mois.plusMonths(1)) {
            List<LigneComptable> duMois = parMois.getOrDefault(mois, List.of());
            BigDecimal produits = duMois.stream().filter(l -> l.compte().startsWith("7"))
                    .map(l -> l.credit().subtract(l.debit())).reduce(Montants.ZERO, BigDecimal::add);
            BigDecimal charges = duMois.stream().filter(l -> l.compte().startsWith("6"))
                    .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add);
            tresorerie = tresorerie.add(duMois.stream().filter(l -> l.numeroCompte().categorie().estTresorerie())
                    .map(LigneComptable::solde).reduce(Montants.ZERO, BigDecimal::add));
            t.ligne(String.format("%02d/%d", mois.getMonthValue(), mois.getYear()), produits, charges,
                    produits.subtract(charges), tresorerie);
            totalProduits = totalProduits.add(produits);
            totalCharges = totalCharges.add(charges);
        }
        t.total("Total", totalProduits, totalCharges, totalProduits.subtract(totalCharges), tresorerie);
        return t.construire(x.societe(), x.periode());
    }
}
