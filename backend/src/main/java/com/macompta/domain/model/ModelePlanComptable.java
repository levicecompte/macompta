package com.macompta.domain.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Modèles de plan comptable proposés à la création d'un dossier (DOS-02). Le PCG livré est un
 * extrait des comptes usuels d'une TPE, à rapprocher du PCG en vigueur (règlement ANC 2014-03
 * modifié par l'ANC 2022-06). Même sans modèle, les comptes techniques indispensables
 * (attente, résultat, banque, caisse) sont créés.
 */
public enum ModelePlanComptable {
    PCG("Plan comptable général"),
    ASSOCIATIONS("Associations (règlement ANC 2018-06)"),
    AUCUN("Aucun modèle : comptes techniques seulement");

    private final String libelle;

    ModelePlanComptable(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public List<Compte> comptes() {
        Map<String, String> plan = new LinkedHashMap<>();
        switch (this) {
            case PCG -> {
                plan.putAll(GENERAL);
                plan.putAll(EXPLOITANT);
            }
            case ASSOCIATIONS -> {
                plan.putAll(GENERAL);
                plan.remove("101000");
                plan.putAll(ASSOCIATION);
            }
            case AUCUN -> plan.putAll(TECHNIQUES);
        }
        plan.putAll(TECHNIQUES);
        List<Compte> comptes = new ArrayList<>();
        plan.forEach((numero, libelle) -> comptes.add(compte(numero, libelle)));
        comptes.sort((a, b) -> a.numero().compareTo(b.numero()));
        return comptes;
    }

    private static Compte compte(String numero, String libelle) {
        Compte compte = Compte.ouvrir(new NumeroCompte(numero), libelle);
        if (compte.tva() != null && TAUX.containsKey(numero)) {
            return compte.modifier(libelle, compte.options(), null, null,
                    new FicheTva(compte.tva().type(), new BigDecimal(TAUX.get(numero))));
        }
        NumeroCompte tvaParDefaut = tvaParDefaut(numero);
        if (tvaParDefaut != null) {
            return compte.modifier(libelle, compte.options().avecTvaEtContrepartie(tvaParDefaut, null), compte.tiers(), null, null);
        }
        return compte;
    }

    /** Compte de TVA proposé en saisie guidée : 20 % collectée sur les ventes, déductible sur les achats. */
    private static NumeroCompte tvaParDefaut(String numero) {
        if (numero.startsWith("70")) {
            return new NumeroCompte("445710");
        }
        if (numero.startsWith("21")) {
            return new NumeroCompte("445620");
        }
        boolean achatTaxable = numero.startsWith("60") || numero.startsWith("61")
                || (numero.startsWith("62") && !NON_TAXABLES.contains(numero));
        return achatTaxable && !numero.startsWith("603") ? new NumeroCompte("445660") : null;
    }

    private static final Set<String> NON_TAXABLES = Set.of("627000", "628100");

    private static final Map<String, String> TAUX = Map.of(
            "445620", "20", "445660", "20", "445661", "10", "445662", "5.5",
            "445710", "20", "445711", "10", "445712", "5.5", "445713", "2.1");

    private static final Map<String, String> TECHNIQUES = ordonne(
            "120000", "Résultat de l'exercice (bénéfice)",
            "129000", "Résultat de l'exercice (perte)",
            "411000", "Clients",
            "401000", "Fournisseurs",
            "445510", "TVA à décaisser",
            "445660", "TVA déductible sur autres biens et services",
            "445670", "Crédit de TVA à reporter",
            "445710", "TVA collectée 20 %",
            "471000", "Compte d'attente",
            "512000", "Banque",
            "530000", "Caisse");

    private static final Map<String, String> EXPLOITANT = ordonne(
            "101000", "Capital",
            "108000", "Compte de l'exploitant",
            "644000", "Rémunération du travail de l'exploitant",
            "646000", "Cotisations sociales personnelles de l'exploitant");

    private static final Map<String, String> ASSOCIATION = ordonne(
            "102000", "Fonds propres sans droit de reprise",
            "103000", "Fonds propres avec droit de reprise",
            "194000", "Fonds reportés et dédiés",
            "754100", "Dons manuels",
            "756000", "Cotisations",
            "860000", "Emplois des contributions volontaires en nature",
            "870000", "Contributions volontaires en nature");

    private static final Map<String, String> GENERAL = ordonne(
            "101000", "Capital",
            "104000", "Primes liées au capital social",
            "106100", "Réserve légale",
            "106800", "Autres réserves",
            "110000", "Report à nouveau (solde créditeur)",
            "119000", "Report à nouveau (solde débiteur)",
            "131000", "Subventions d'équipement",
            "151000", "Provisions pour risques",
            "164000", "Emprunts auprès des établissements de crédit",
            "165000", "Dépôts et cautionnements reçus",
            "168800", "Intérêts courus",
            "201000", "Frais d'établissement",
            "205000", "Concessions, brevets, licences, logiciels",
            "207000", "Fonds commercial",
            "211000", "Terrains",
            "213000", "Constructions",
            "215400", "Matériel industriel",
            "218100", "Installations générales, agencements",
            "218200", "Matériel de transport",
            "218300", "Matériel de bureau et informatique",
            "218400", "Mobilier",
            "261000", "Titres de participation",
            "275000", "Dépôts et cautionnements versés",
            "280500", "Amortissements des concessions, brevets, logiciels",
            "281300", "Amortissements des constructions",
            "281540", "Amortissements du matériel industriel",
            "281810", "Amortissements des installations générales",
            "281820", "Amortissements du matériel de transport",
            "281830", "Amortissements du matériel de bureau et informatique",
            "281840", "Amortissements du mobilier",
            "310000", "Matières premières",
            "355000", "Produits finis",
            "370000", "Stocks de marchandises",
            "404000", "Fournisseurs d'immobilisations",
            "408000", "Fournisseurs - factures non parvenues",
            "409100", "Fournisseurs - avances et acomptes versés",
            "416000", "Clients douteux ou litigieux",
            "418000", "Clients - factures à établir",
            "419100", "Clients - avances et acomptes reçus",
            "421000", "Personnel - rémunérations dues",
            "425000", "Personnel - avances et acomptes",
            "431000", "Sécurité sociale",
            "437000", "Autres organismes sociaux",
            "437300", "Caisses de retraite et de prévoyance",
            "442100", "Prélèvement à la source",
            "444000", "État - impôt sur les bénéfices",
            "445620", "TVA déductible sur immobilisations",
            "445661", "TVA déductible sur biens et services 10 %",
            "445662", "TVA déductible sur biens et services 5,5 %",
            "445711", "TVA collectée 10 %",
            "445712", "TVA collectée 5,5 %",
            "445713", "TVA collectée 2,1 %",
            "445800", "Taxes sur le chiffre d'affaires à régulariser",
            "445810", "Acomptes - régime simplifié d'imposition",
            "445830", "Remboursement de taxes sur le chiffre d'affaires demandé",
            "447000", "Autres impôts, taxes et versements assimilés",
            "455000", "Associés - comptes courants",
            "467000", "Autres comptes débiteurs ou créditeurs",
            "486000", "Charges constatées d'avance",
            "487000", "Produits constatés d'avance",
            "511200", "Chèques à encaisser",
            "514000", "Chèques postaux",
            "580000", "Virements internes",
            "601000", "Achats de matières premières",
            "602200", "Fournitures consommables",
            "603100", "Variation des stocks de matières premières",
            "603700", "Variation des stocks de marchandises",
            "604000", "Achats d'études et prestations de services",
            "606100", "Fournitures non stockables (eau, énergie)",
            "606300", "Fournitures d'entretien et de petit équipement",
            "606400", "Fournitures administratives",
            "607000", "Achats de marchandises",
            "609000", "Rabais, remises et ristournes obtenus sur achats",
            "611000", "Sous-traitance générale",
            "613200", "Locations immobilières",
            "613500", "Locations mobilières",
            "614000", "Charges locatives et de copropriété",
            "615000", "Entretien et réparations",
            "616000", "Primes d'assurances",
            "618100", "Documentation générale",
            "622600", "Honoraires",
            "622700", "Frais d'actes et de contentieux",
            "623000", "Publicité, publications, relations publiques",
            "624000", "Transports de biens",
            "625100", "Voyages et déplacements",
            "625600", "Missions",
            "625700", "Réceptions",
            "626000", "Frais postaux et de télécommunications",
            "627000", "Services bancaires et assimilés",
            "628100", "Concours divers (cotisations)",
            "631000", "Impôts et taxes sur rémunérations",
            "635110", "Cotisation foncière des entreprises",
            "635400", "Droits d'enregistrement et de timbre",
            "637000", "Autres impôts et taxes",
            "641000", "Rémunérations du personnel",
            "645000", "Charges de sécurité sociale et de prévoyance",
            "651000", "Redevances pour concessions, brevets, licences",
            "654000", "Pertes sur créances irrécouvrables",
            "658000", "Charges diverses de gestion courante",
            "661100", "Intérêts des emprunts et dettes",
            "665000", "Escomptes accordés",
            "666000", "Pertes de change",
            "671200", "Pénalités, amendes fiscales et pénales",
            "675000", "Valeurs comptables des éléments d'actif cédés",
            "681100", "Dotations aux amortissements des immobilisations",
            "681700", "Dotations aux dépréciations des actifs circulants",
            "695000", "Impôts sur les bénéfices",
            "701000", "Ventes de produits finis",
            "704000", "Travaux",
            "706000", "Prestations de services",
            "707000", "Ventes de marchandises",
            "708500", "Ports et frais accessoires facturés",
            "709000", "Rabais, remises et ristournes accordés",
            "713000", "Variation des stocks (en-cours, produits)",
            "721000", "Production immobilisée",
            "740000", "Subventions d'exploitation",
            "758000", "Produits divers de gestion courante",
            "761000", "Produits de participations",
            "764000", "Revenus des valeurs mobilières de placement",
            "765000", "Escomptes obtenus",
            "766000", "Gains de change",
            "768000", "Autres produits financiers",
            "771800", "Autres produits exceptionnels sur opérations de gestion",
            "775000", "Produits des cessions d'éléments d'actif",
            "781100", "Reprises sur amortissements des immobilisations",
            "791000", "Transferts de charges d'exploitation");

    private static Map<String, String> ordonne(String... paires) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < paires.length; i += 2) {
            map.put(paires[i], paires[i + 1]);
        }
        return map;
    }
}
