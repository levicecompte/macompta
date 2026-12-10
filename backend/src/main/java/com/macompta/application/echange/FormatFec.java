package com.macompta.application.echange;

import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CategorieCompte;
import com.macompta.domain.model.LigneComptable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fichier des écritures comptables (FEC, article A47 A-1 du LPF) : dix-huit colonnes séparées par une
 * tabulation, dates AAAAMMJJ, montants à virgule décimale, en-tête sur la première ligne.
 */
public final class FormatFec {

    public static final List<String> COLONNES = List.of(
            "JournalCode", "JournalLib", "EcritureNum", "EcritureDate", "CompteNum", "CompteLib", "CompAuxNum",
            "CompAuxLib", "PieceRef", "PieceDate", "EcritureLib", "Debit", "Credit", "EcritureLet", "DateLet",
            "ValidDate", "Montantdevise", "Idevise");

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String FIN_DE_LIGNE = "\r\n";

    private FormatFec() {
    }

    /** Une ligne du fichier. */
    public record LigneFec(String journalCode, String journalLib, String ecritureNum, LocalDate ecritureDate,
                           String compteNum, String compteLib, String compAuxNum, String compAuxLib, String pieceRef,
                           LocalDate pieceDate, String ecritureLib, BigDecimal debit, BigDecimal credit,
                           String ecritureLet, LocalDate dateLet, LocalDate validDate) {
    }

    /** Compte à porter dans le FEC : compte collectif et, pour un tiers détaillé, compte auxiliaire. */
    private record Comptes(String general, String auxiliaire) {
    }

    private static Comptes comptes(LigneComptable l) {
        CategorieCompte categorie = l.numeroCompte().categorie();
        boolean tiers = categorie == CategorieCompte.CLIENT || categorie == CategorieCompte.FOURNISSEUR;
        if (!tiers) {
            return new Comptes(l.compte(), null);
        }
        String collectif = (l.compte().substring(0, 3) + "000000").substring(0, 6);
        return l.compte().equals(collectif) ? new Comptes(l.compte(), null) : new Comptes(collectif, l.compte());
    }

    /**
     * Exporte les lignes validées dans l'ordre reçu (chronologique). La date de lettrage est celle de
     * la dernière ligne du groupe lettré, la comptabilité ne conservant pas la date du lettrage.
     */
    public static String exporter(List<LigneComptable> lignes, Map<String, String> libellesJournaux) {
        Map<String, LocalDate> dateLettrage = new HashMap<>();
        for (LigneComptable l : lignes) {
            if (l.lettrage() != null) {
                dateLettrage.merge(l.compte() + "|" + l.lettrage(), l.date(), (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        StringBuilder fichier = new StringBuilder(String.join("\t", COLONNES)).append(FIN_DE_LIGNE);
        for (LigneComptable l : lignes) {
            Comptes comptes = comptes(l);
            String numero = l.numeroMouvement() == null ? "" : l.numeroMouvement().toString();
            String piece = l.piece() != null ? l.piece() : numero;
            String libelleCompte = comptes.auxiliaire() == null ? l.libelleCompte() : libelleCollectif(l);
            fichier.append(String.join("\t",
                    l.journal(),
                    nettoyer(libellesJournaux.getOrDefault(l.journal(), l.journal())),
                    numero,
                    DATE.format(l.date()),
                    comptes.general(),
                    nettoyer(libelleCompte),
                    comptes.auxiliaire() == null ? "" : comptes.auxiliaire(),
                    comptes.auxiliaire() == null ? "" : nettoyer(l.libelleCompte()),
                    nettoyer(piece),
                    DATE.format(l.date()),
                    nettoyer(l.libelleAffiche()),
                    montant(l.debit()),
                    montant(l.credit()),
                    l.lettrage() == null ? "" : l.lettrage(),
                    l.lettrage() == null ? "" : DATE.format(dateLettrage.get(l.compte() + "|" + l.lettrage())),
                    l.valideLe() == null ? "" : DATE.format(l.valideLe()),
                    "",
                    "")).append(FIN_DE_LIGNE);
        }
        return fichier.toString();
    }

    private static String libelleCollectif(LigneComptable l) {
        return l.compte().startsWith("41") ? "Clients" : "Fournisseurs";
    }

    private static String montant(BigDecimal montant) {
        return montant.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Une tabulation ou un saut de ligne dans un libellé casserait la structure du fichier. */
    private static String nettoyer(String texte) {
        return texte == null ? "" : texte.replaceAll("[\\t\\r\\n]+", " ").strip();
    }

    /** Relit un FEC ; le séparateur (tabulation, « | » ou « ; ») est détecté sur l'en-tête. */
    public static List<LigneFec> lire(String contenu) {
        List<String> lignes = contenu.lines().filter(l -> !l.isBlank()).toList();
        if (lignes.isEmpty()) {
            throw new RegleMetierException("Le fichier FEC est vide");
        }
        String entete = lignes.getFirst().replace("﻿", "");
        String separateur = entete.contains("\t") ? "\t" : entete.contains("|") ? "\\|" : ";";
        Map<String, Integer> index = new HashMap<>();
        String[] noms = entete.split(separateur, -1);
        for (int i = 0; i < noms.length; i++) {
            index.put(noms[i].strip().toLowerCase(), i);
        }
        for (String obligatoire : List.of("JournalCode", "EcritureNum", "EcritureDate", "CompteNum", "Debit", "Credit")) {
            if (!index.containsKey(obligatoire.toLowerCase())) {
                throw new RegleMetierException("Colonne FEC absente de l'en-tête : " + obligatoire);
            }
        }
        List<LigneFec> resultat = new ArrayList<>();
        for (int n = 1; n < lignes.size(); n++) {
            String[] c = lignes.get(n).split(separateur, -1);
            final int numeroLigne = n + 1;
            java.util.function.Function<String, String> champ = nom -> {
                Integer i = index.get(nom.toLowerCase());
                return i == null || i >= c.length ? "" : c[i].strip();
            };
            try {
                resultat.add(new LigneFec(champ.apply("JournalCode"), champ.apply("JournalLib"), champ.apply("EcritureNum"),
                        date(champ.apply("EcritureDate")), champ.apply("CompteNum"), champ.apply("CompteLib"),
                        champ.apply("CompAuxNum"), champ.apply("CompAuxLib"), champ.apply("PieceRef"),
                        date(champ.apply("PieceDate")), champ.apply("EcritureLib"), montant(champ.apply("Debit")),
                        montant(champ.apply("Credit")), champ.apply("EcritureLet"), date(champ.apply("DateLet")),
                        date(champ.apply("ValidDate"))));
            } catch (RegleMetierException e) {
                throw new RegleMetierException("Ligne " + numeroLigne + " du FEC : " + e.getMessage());
            }
        }
        return resultat;
    }

    private static LocalDate date(String texte) {
        if (texte.isEmpty()) {
            return null;
        }
        for (DateTimeFormatter format : List.of(DATE, DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("dd/MM/yyyy"))) {
            try {
                return LocalDate.parse(texte, format);
            } catch (DateTimeParseException ignore) {
                // format suivant
            }
        }
        throw new RegleMetierException("date illisible « " + texte + " »");
    }

    private static BigDecimal montant(String texte) {
        if (texte.isEmpty()) {
            return BigDecimal.ZERO.setScale(2);
        }
        try {
            return new BigDecimal(texte.replace(" ", "").replace(',', '.')).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new RegleMetierException("montant illisible « " + texte + " »");
        }
    }
}
