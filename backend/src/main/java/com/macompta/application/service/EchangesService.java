package com.macompta.application.service;

import com.macompta.application.echange.FormatFec;
import com.macompta.application.echange.FormatFec.LigneFec;
import com.macompta.application.port.in.EchangesUseCase;
import com.macompta.application.port.in.Fichier;
import com.macompta.application.port.in.SaisieUseCase;
import com.macompta.application.port.out.BalanceReader;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.DomainException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneBalance;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.StatutEcriture;
import com.macompta.domain.model.TypeJournal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class EchangesService implements EchangesUseCase {

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final BalanceReader balances;
    private final SaisieUseCase saisie;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public EchangesService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                           BalanceReader balances, SaisieUseCase saisie, DossierRepository dossiers,
                           Transactions transactions, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.balances = Objects.requireNonNull(balances);
        this.saisie = Objects.requireNonNull(saisie);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    // --- FEC ------------------------------------------------------------------------------------

    @Override
    public Fichier exporterFec(UUID dossierId, UUID exerciceId) {
        Dossier dossier = chargeur.dossier(dossierId);
        Exercice exercice = chargeur.exerciceOuCourant(dossierId, exerciceId, LocalDate.now(horloge));
        FichierFec fec = FichierFec.generer(ecritures, journaux, dossier, exercice);
        return new Fichier(fec.nom(), "text/plain;charset=UTF-8", fec.contenu());
    }

    @Override
    public ResultatImport importerFec(UUID dossierId, String contenu) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            List<LigneFec> fec = FormatFec.lire(contenu);
            List<String> avertissements = new ArrayList<>();
            if (fec.isEmpty()) {
                throw new RegleMetierException("Le fichier FEC ne contient aucune écriture");
            }
            Map<String, String> aCreer = comptesAImporter(dossierId, fec);
            comptes.enregistrerAbsents(dossierId, aCreer.entrySet().stream()
                    .map(e -> Compte.ouvrir(new NumeroCompte(e.getKey()), e.getValue())).toList());

            Map<String, String> codesJournaux = new LinkedHashMap<>();
            int journauxCrees = creerJournaux(dossierId, fec, codesJournaux, avertissements);

            Map<String, List<LigneFec>> groupes = new LinkedHashMap<>();
            for (LigneFec l : fec) {
                String cle = l.journalCode() + "|" + (!l.ecritureNum().isBlank() ? l.ecritureNum() : l.ecritureDate() + "/" + l.pieceRef());
                groupes.computeIfAbsent(cle, k -> new ArrayList<>()).add(l);
            }
            int nbLignes = 0;
            boolean pieceTronquee = false;
            for (List<LigneFec> groupe : groupes.values()) {
                LigneFec premiere = groupe.getFirst();
                List<SaisieUseCase.Ligne> lignes = new ArrayList<>();
                for (LigneFec l : groupe) {
                    if (l.debit().signum() == 0 && l.credit().signum() == 0) {
                        continue;
                    }
                    if (l.debit().signum() != 0 && l.credit().signum() != 0) {
                        throw new RegleMetierException(contexte(premiere) + " : une ligne ne peut porter à la fois un débit et un crédit");
                    }
                    lignes.add(new SaisieUseCase.Ligne(compteRetenu(l), limiter(l.ecritureLib(), 255),
                            l.debit().signum() != 0 ? l.debit() : null, l.credit().signum() != 0 ? l.credit() : null,
                            null, null, null, null, null));
                }
                String piece = premiere.pieceRef().isBlank() ? null : premiere.pieceRef();
                if (piece != null && piece.length() > 15) {
                    piece = piece.substring(0, 15);
                    pieceTronquee = true;
                }
                String libelle = groupe.stream().map(LigneFec::ecritureLib).filter(s -> !s.isBlank()).findFirst()
                        .orElse(piece != null ? piece : "Écriture importée");
                try {
                    saisie.saisir(dossierId, new SaisieUseCase.Saisie(codesJournaux.get(premiere.journalCode()),
                            premiere.ecritureDate(), piece, limiter(libelle, 255), StatutEcriture.BROUILLARD, lignes,
                            false, true));
                } catch (DomainException e) {
                    throw new RegleMetierException(contexte(premiere) + " : " + e.getMessage());
                }
                nbLignes += lignes.size();
            }
            if (pieceTronquee) {
                avertissements.add("Des références de pièce de plus de 15 caractères ont été tronquées");
            }
            if (fec.stream().anyMatch(l -> !l.ecritureLet().isBlank())) {
                avertissements.add("Le lettrage du fichier n'est pas repris : relettrez les comptes de tiers");
            }
            avertissements.add("Les écritures sont importées en brouillard : relisez-les puis validez-les");
            return new ResultatImport(groupes.size(), nbLignes, aCreer.size(), journauxCrees, avertissements);
        });
    }

    private static String contexte(LigneFec l) {
        return "Écriture " + (l.ecritureNum().isBlank() ? "du " + Dates.fr(l.ecritureDate()) : "n° " + l.ecritureNum())
                + " du journal " + l.journalCode();
    }

    private static String limiter(String texte, int max) {
        String t = texte == null ? "" : texte.strip();
        return t.length() > max ? t.substring(0, max) : (t.isEmpty() ? null : t);
    }

    /** Compte auxiliaire s'il est exploitable comme compte du plan, sinon compte général. */
    private static String compteRetenu(LigneFec l) {
        if (!l.compAuxNum().isBlank()) {
            try {
                return new NumeroCompte(l.compAuxNum()).valeur();
            } catch (DomainException ignore) {
                // l'auxiliaire n'est pas un numéro de compte valide : on retombe sur le compte général
            }
        }
        try {
            return new NumeroCompte(l.compteNum()).valeur();
        } catch (DomainException e) {
            throw new RegleMetierException(contexte(l) + " : " + e.getMessage());
        }
    }

    private Map<String, String> comptesAImporter(UUID dossierId, List<LigneFec> fec) {
        Set<String> existants = comptes.tousParNumero(dossierId).stream().map(c -> c.numero().valeur()).collect(Collectors.toSet());
        Map<String, String> aCreer = new LinkedHashMap<>();
        for (LigneFec l : fec) {
            String numero = compteRetenu(l);
            if (!existants.contains(numero) && !aCreer.containsKey(numero)) {
                String libelle = !l.compAuxLib().isBlank() && numero.equals(l.compAuxNum()) ? l.compAuxLib() : l.compteLib();
                aCreer.put(numero, libelle.isBlank() ? "Compte " + numero : limiter(libelle, 255));
            }
        }
        return aCreer;
    }

    private int creerJournaux(UUID dossierId, List<LigneFec> fec, Map<String, String> codes, List<String> avertissements) {
        int crees = 0;
        for (LigneFec l : fec) {
            if (codes.containsKey(l.journalCode())) {
                continue;
            }
            String brut = l.journalCode().strip().toUpperCase(Locale.ROOT);
            String code = brut.length() > 2 ? brut.substring(0, 2) : brut;
            if (!code.equals(brut)) {
                avertissements.add("Le journal « " + brut + " » est importé sous le code " + code + " (deux caractères au plus)");
            }
            codes.put(l.journalCode(), Journal.validerCode(code));
            if (journaux.parCode(dossierId, code).isEmpty()) {
                String libelle = l.journalLib().isBlank() ? "Journal " + code : l.journalLib();
                TypeJournal type = typeDeJournal(code, libelle);
                NumeroCompte contrepartie = type == TypeJournal.BANQUE || type == TypeJournal.CAISSE
                        ? fec.stream().filter(x -> x.journalCode().equals(l.journalCode()))
                                .map(x -> x.compteNum()).filter(n -> n.startsWith(type == TypeJournal.BANQUE ? "512" : "53"))
                                .findFirst().map(NumeroCompte::optionnel).orElse(null)
                        : null;
                journaux.enregistrer(dossierId, new Journal(code, limiter(libelle, 60), type, contrepartie, false, 1, false));
                crees++;
            }
        }
        return crees;
    }

    private static TypeJournal typeDeJournal(String code, String libelle) {
        String l = sansAccents(libelle);
        if (code.equals(Journal.A_NOUVEAUX) || l.contains("nouveau")) {
            return TypeJournal.A_NOUVEAUX;
        }
        if (l.contains("achat") || code.equals("AC") || code.equals("HA")) {
            return TypeJournal.ACHATS;
        }
        if (l.contains("vente") || code.equals("VE") || code.equals("VT")) {
            return TypeJournal.VENTES;
        }
        if (l.contains("banque") || code.equals("BQ") || code.equals("BA")) {
            return TypeJournal.BANQUE;
        }
        if (l.contains("caisse") || code.equals("CA") || code.equals("CS")) {
            return TypeJournal.CAISSE;
        }
        return TypeJournal.OPERATIONS_DIVERSES;
    }

    private static String sansAccents(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    // --- Balance CSV ------------------------------------------------------------------------------

    @Override
    public Fichier exporterBalance(UUID dossierId, UUID exerciceId) {
        chargeur.dossier(dossierId);
        Exercice exercice = chargeur.exerciceOuCourant(dossierId, exerciceId, LocalDate.now(horloge));
        Set<StatutEcriture> validees = EnumSet.of(StatutEcriture.VALIDEE);
        StringBuilder csv = new StringBuilder("﻿Compte;Libellé;Solde débiteur;Solde créditeur\r\n");
        for (LigneBalance l : balances.calculer(dossierId, CritereLignes.periode(exercice.debut(), exercice.fin(), validees)).lignes()) {
            BigDecimal solde = l.solde();
            csv.append(l.compte().valeur()).append(';').append(l.libelle().replace(';', ',')).append(';')
                    .append(solde.signum() > 0 ? virgule(solde) : "").append(';')
                    .append(solde.signum() < 0 ? virgule(solde.negate()) : "").append("\r\n");
        }
        return new Fichier("balance-" + exercice.libelle() + ".csv", "text/csv;charset=UTF-8",
                csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String virgule(BigDecimal montant) {
        return montant.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    @Override
    public ResultatImport importerBalance(UUID dossierId, String contenu, LocalDate date) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            LocalDate jour = date != null ? date : chargeur.exerciceOuCourant(dossierId, null, LocalDate.now(horloge)).debut();
            List<String[]> lignes = lireCsv(contenu);
            if (lignes.isEmpty()) {
                throw new RegleMetierException("Le fichier de balance est vide");
            }
            int iCompte = 0;
            int iLibelle = 1;
            int iDebit = 2;
            int iCredit = 3;
            if (estEntete(lignes.getFirst())) {
                String[] entete = lignes.removeFirst();
                iCompte = colonne(entete, iCompte, "compte", "numero", "numerodecompte", "ncompte");
                iLibelle = colonne(entete, iLibelle, "libelle", "intitule");
                iDebit = colonne(entete, iDebit, "debit", "soldedebiteur", "debiteur");
                iCredit = colonne(entete, iCredit, "credit", "soldecrediteur", "crediteur");
            }
            Set<String> existants = comptes.tousParNumero(dossierId).stream().map(c -> c.numero().valeur()).collect(Collectors.toSet());
            Map<String, String> aCreer = new LinkedHashMap<>();
            List<SaisieUseCase.Ligne> report = new ArrayList<>();
            int numeroLigne = 1;
            for (String[] c : lignes) {
                numeroLigne++;
                String numero;
                try {
                    numero = new NumeroCompte(cellule(c, iCompte)).valeur();
                } catch (DomainException e) {
                    throw new RegleMetierException("Ligne " + numeroLigne + " de la balance : " + e.getMessage());
                }
                BigDecimal solde = montant(cellule(c, iDebit), numeroLigne).subtract(montant(cellule(c, iCredit), numeroLigne));
                if (solde.signum() == 0) {
                    continue;
                }
                if (!existants.contains(numero)) {
                    String libelle = limiter(cellule(c, iLibelle), 255);
                    aCreer.putIfAbsent(numero, libelle != null ? libelle : "Compte " + numero);
                }
                report.add(solde.signum() > 0
                        ? SaisieUseCase.Ligne.debit(numero, solde) : SaisieUseCase.Ligne.credit(numero, solde.negate()));
            }
            if (report.size() < 2) {
                throw new RegleMetierException("La balance doit comporter au moins deux comptes soldés");
            }
            comptes.enregistrerAbsents(dossierId, aCreer.entrySet().stream()
                    .map(e -> Compte.ouvrir(new NumeroCompte(e.getKey()), e.getValue())).toList());
            List<String> avertissements = new ArrayList<>();
            BigDecimal ecart = report.stream().map(l -> l.debit() == null ? Montants.ZERO : l.debit())
                    .reduce(Montants.ZERO, BigDecimal::add)
                    .subtract(report.stream().map(l -> l.credit() == null ? Montants.ZERO : l.credit()).reduce(Montants.ZERO, BigDecimal::add));
            if (ecart.signum() != 0) {
                avertissements.add("La balance n'est pas équilibrée : l'écart de " + ecart.abs().toPlainString()
                        + " est porté au compte d'attente");
            }
            saisie.saisir(dossierId, new SaisieUseCase.Saisie(Journal.A_NOUVEAUX, jour, null,
                    "Balance d'ouverture importée", StatutEcriture.BROUILLARD, report, true, false));
            avertissements.add("L'écriture d'à-nouveaux est en brouillard : validez-la après relecture");
            return new ResultatImport(1, report.size() + (ecart.signum() != 0 ? 1 : 0), aCreer.size(), 0, avertissements);
        });
    }

    private static List<String[]> lireCsv(String contenu) {
        List<String> lignes = contenu.replace("﻿", "").lines().filter(l -> !l.isBlank()).toList();
        if (lignes.isEmpty()) {
            return new ArrayList<>();
        }
        String premiere = lignes.getFirst();
        String separateur = premiere.contains(";") ? ";" : premiere.contains("\t") ? "\t" : ",";
        List<String[]> resultat = new ArrayList<>();
        for (String ligne : lignes) {
            resultat.add(ligne.split(java.util.regex.Pattern.quote(separateur), -1));
        }
        return resultat;
    }

    private static boolean estEntete(String[] ligne) {
        String premiere = sansAccents(ligne[0]).replaceAll("[^a-z0-9]", "");
        return !premiere.isEmpty() && !Character.isDigit(premiere.charAt(0));
    }

    private static int colonne(String[] entete, int parDefaut, String... noms) {
        for (int i = 0; i < entete.length; i++) {
            String n = sansAccents(entete[i]).replaceAll("[^a-z0-9]", "");
            for (String nom : noms) {
                if (n.equals(nom)) {
                    return i;
                }
            }
        }
        return parDefaut;
    }

    private static String cellule(String[] ligne, int index) {
        return index < ligne.length ? ligne[index].strip() : "";
    }

    private static BigDecimal montant(String texte, int numeroLigne) {
        if (texte.isEmpty()) {
            return Montants.ZERO;
        }
        try {
            return new BigDecimal(texte.replace(" ", "").replace(" ", "").replace(',', '.')).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new RegleMetierException("Ligne " + numeroLigne + " de la balance : montant illisible « " + texte + " »");
        }
    }
}
