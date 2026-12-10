package com.macompta.application.echange;

import com.macompta.domain.exception.RegleMetierException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lecture des relevés bancaires : texte à colonnes, QIF, OFX et CFONB 120 (CPT-13, BQ-04). */
public final class LecteurReleve {

    private LecteurReleve() {
    }

    public static List<OperationReleve> lire(String contenu, FormatReleve format, ConfigurationCsv csv) {
        if (contenu == null || contenu.isBlank()) {
            throw new RegleMetierException("Le fichier de relevé est vide");
        }
        String texte = contenu.startsWith("﻿") ? contenu.substring(1) : contenu;
        List<OperationReleve> operations = switch (format == null ? FormatReleve.CSV : format) {
            case CSV -> csv(texte, csv == null ? ConfigurationCsv.parDefaut() : csv);
            case QIF_FR -> qif(texte, false);
            case QIF_US -> qif(texte, true);
            case OFX -> ofx(texte);
            case CFONB -> cfonb(texte);
        };
        if (operations.isEmpty()) {
            throw new RegleMetierException("Aucune opération reconnue dans le relevé : vérifiez le format choisi");
        }
        return operations;
    }

    static List<OperationReleve> csv(String texte, ConfigurationCsv config) {
        List<String> lignes = Arrays.stream(texte.split("\\R")).toList();
        int fin = lignes.size() - config.lignesFinIgnorees();
        List<OperationReleve> operations = new ArrayList<>();
        DateTimeFormatter format = DateTimeFormatter.ofPattern(config.formatDate());
        for (int i = config.lignesDebutIgnorees(); i < fin; i++) {
            String ligne = lignes.get(i);
            if (ligne.isBlank()) {
                continue;
            }
            List<String> colonnes = decouper(ligne, config.separateur());
            if (colonnes.size() > ConfigurationCsv.COLONNES_MAX) {
                throw new RegleMetierException("Ligne " + (i + 1) + " : plus de " + ConfigurationCsv.COLONNES_MAX + " colonnes");
            }
            try {
                LocalDate date = LocalDate.parse(colonne(colonnes, config.colonneDate()), format);
                String libelle = colonne(colonnes, config.colonneLibelle());
                BigDecimal montant;
                if (config.colonneMontant() != null) {
                    montant = montant(colonne(colonnes, config.colonneMontant()));
                } else {
                    BigDecimal debit = montantOuZero(colonne(colonnes, config.colonneDebit()));
                    BigDecimal credit = montantOuZero(colonne(colonnes, config.colonneCredit()));
                    montant = credit.abs().subtract(debit.abs());
                }
                if (montant.signum() != 0) {
                    operations.add(new OperationReleve(date, libelle, montant, null));
                }
            } catch (DateTimeParseException | NumberFormatException | IndexOutOfBoundsException e) {
                throw new RegleMetierException("Ligne " + (i + 1) + " du relevé illisible : « " + ligne.strip() + " »");
            }
        }
        return operations;
    }

    static List<OperationReleve> qif(String texte, boolean datesAmericaines) {
        List<OperationReleve> operations = new ArrayList<>();
        LocalDate date = null;
        BigDecimal montant = null;
        String libelle = null;
        String memo = null;
        String numero = null;
        for (String brute : texte.split("\\R")) {
            String ligne = brute.strip();
            if (ligne.isEmpty() || ligne.startsWith("!")) {
                continue;
            }
            char code = ligne.charAt(0);
            String valeur = ligne.substring(1).strip();
            switch (code) {
                case 'D' -> date = dateQif(valeur, datesAmericaines);
                case 'T', 'U' -> montant = montant(valeur);
                case 'P' -> libelle = valeur;
                case 'M' -> memo = valeur;
                case 'N' -> numero = valeur;
                case '^' -> {
                    if (date != null && montant != null && montant.signum() != 0) {
                        String texteLibelle = libelle != null ? libelle : (memo != null ? memo : "Opération");
                        operations.add(new OperationReleve(date, texteLibelle, montant, numero));
                    }
                    date = null;
                    montant = null;
                    libelle = null;
                    memo = null;
                    numero = null;
                }
                default -> {
                    // Zones QIF non utilisées (catégorie, adresse...).
                }
            }
        }
        return operations;
    }

    private static LocalDate dateQif(String valeur, boolean americaine) {
        String[] parties = valeur.replace('\'', '/').replace('-', '/').replace('.', '/').split("/");
        if (parties.length != 3) {
            throw new RegleMetierException("Date QIF illisible : " + valeur);
        }
        int a = Integer.parseInt(parties[0].strip());
        int b = Integer.parseInt(parties[1].strip());
        int annee = Integer.parseInt(parties[2].strip());
        if (annee < 100) {
            annee += annee < 70 ? 2000 : 1900;
        }
        return americaine ? LocalDate.of(annee, a, b) : LocalDate.of(annee, b, a);
    }

    private static final Pattern TRANSACTION_OFX = Pattern.compile("<STMTTRN>(.*?)(</STMTTRN>|(?=<STMTTRN>)|(?=</BANKTRANLIST>))",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    static List<OperationReleve> ofx(String texte) {
        List<OperationReleve> operations = new ArrayList<>();
        Matcher matcher = TRANSACTION_OFX.matcher(texte);
        while (matcher.find()) {
            String bloc = matcher.group(1);
            String date = balise(bloc, "DTPOSTED");
            String montant = balise(bloc, "TRNAMT");
            if (date == null || montant == null || date.length() < 8) {
                continue;
            }
            String nom = balise(bloc, "NAME");
            String memo = balise(bloc, "MEMO");
            String libelle = nom != null ? nom : (memo != null ? memo : "Opération");
            BigDecimal valeur = montant(montant);
            if (valeur.signum() != 0) {
                operations.add(new OperationReleve(LocalDate.parse(date.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE),
                        libelle, valeur, balise(bloc, "FITID")));
            }
        }
        return operations;
    }

    private static String balise(String bloc, String nom) {
        Matcher m = Pattern.compile("<" + nom + ">\\s*([^<\\r\\n]*)", Pattern.CASE_INSENSITIVE).matcher(bloc);
        return m.find() ? m.group(1).strip() : null;
    }

    /**
     * CFONB 120 : enregistrements 04 (opération) complétés par des 05 (libellé). Montant sur
     * 14 positions dont la dernière porte le signe ({, A-I positifs ; }, J-R négatifs).
     */
    static List<OperationReleve> cfonb(String texte) {
        List<OperationReleve> operations = new ArrayList<>();
        for (String brute : texte.split("\\R")) {
            if (brute.length() < 104) {
                continue;
            }
            String ligne = brute.length() < 120 ? String.format("%-120s", brute) : brute;
            String code = ligne.substring(0, 2);
            if ("05".equals(code) && !operations.isEmpty()) {
                OperationReleve derniere = operations.removeLast();
                String complement = ligne.substring(48, 79).strip();
                operations.add(new OperationReleve(derniere.date(), (derniere.libelle() + " " + complement).strip(),
                        derniere.montant(), derniere.reference()));
                continue;
            }
            if (!"04".equals(code)) {
                continue;
            }
            int decimales = Character.isDigit(ligne.charAt(19)) ? ligne.charAt(19) - '0' : 2;
            String jjmmaa = ligne.substring(34, 40);
            LocalDate date = LocalDate.of(2000 + Integer.parseInt(jjmmaa.substring(4, 6)),
                    Integer.parseInt(jjmmaa.substring(2, 4)), Integer.parseInt(jjmmaa.substring(0, 2)));
            String libelle = ligne.substring(48, 79).strip();
            BigDecimal montant = montantCfonb(ligne.substring(90, 104), decimales);
            String reference = ligne.substring(104, 120).strip();
            operations.add(new OperationReleve(date, libelle.isEmpty() ? "Opération" : libelle, montant,
                    reference.isEmpty() ? null : reference));
        }
        return operations;
    }

    static BigDecimal montantCfonb(String zone, int decimales) {
        char signe = zone.charAt(zone.length() - 1);
        int chiffre;
        boolean negatif;
        if (signe == '{') {
            chiffre = 0;
            negatif = false;
        } else if (signe == '}') {
            chiffre = 0;
            negatif = true;
        } else if (signe >= 'A' && signe <= 'I') {
            chiffre = signe - 'A' + 1;
            negatif = false;
        } else if (signe >= 'J' && signe <= 'R') {
            chiffre = signe - 'J' + 1;
            negatif = true;
        } else {
            throw new RegleMetierException("Montant CFONB illisible : " + zone);
        }
        BigDecimal valeur = new BigDecimal(zone.substring(0, zone.length() - 1).strip() + chiffre).movePointLeft(decimales);
        return negatif ? valeur.negate() : valeur;
    }

    /** Montant écrit à la française (1 234,56) ou à l'anglaise (1,234.56), signe éventuel. */
    static BigDecimal montant(String texte) {
        String v = texte.replace(" ", "").replace(" ", "").replace(" ", "").replace("€", "").strip();
        if (v.endsWith("-")) {
            v = "-" + v.substring(0, v.length() - 1);
        }
        int virgule = v.lastIndexOf(',');
        int point = v.lastIndexOf('.');
        if (virgule > point) {
            v = v.replace(".", "").replace(',', '.');
        } else {
            v = v.replace(",", "");
        }
        return new BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static BigDecimal montantOuZero(String texte) {
        return texte == null || texte.isBlank() ? BigDecimal.ZERO : montant(texte);
    }

    private static String colonne(List<String> colonnes, int numero) {
        return colonnes.get(numero - 1).strip();
    }

    /** Découpe une ligne en respectant les guillemets. */
    static List<String> decouper(String ligne, String separateur) {
        List<String> colonnes = new ArrayList<>();
        StringBuilder courant = new StringBuilder();
        boolean entreGuillemets = false;
        for (int i = 0; i < ligne.length(); i++) {
            char c = ligne.charAt(i);
            if (c == '"') {
                if (entreGuillemets && i + 1 < ligne.length() && ligne.charAt(i + 1) == '"') {
                    courant.append('"');
                    i++;
                } else {
                    entreGuillemets = !entreGuillemets;
                }
            } else if (!entreGuillemets && ligne.startsWith(separateur, i)) {
                colonnes.add(courant.toString());
                courant.setLength(0);
                i += separateur.length() - 1;
            } else {
                courant.append(c);
            }
        }
        colonnes.add(courant.toString());
        return colonnes;
    }
}
