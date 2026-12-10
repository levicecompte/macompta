package com.macompta.application.service;

import com.macompta.application.echange.FormatFec;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.StatutEcriture;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Fichier des écritures d'un exercice : contenu, nom réglementaire et empreinte SHA-256. */
record FichierFec(String nom, byte[] contenu, String empreinte) {

    static FichierFec generer(EcritureRepository ecritures, JournalRepository journaux, Dossier dossier, Exercice exercice) {
        UUID id = dossier.id();
        List<LigneComptable> lignes = ecritures.lignes(id,
                CritereLignes.periode(exercice.debut(), exercice.fin(), EnumSet.of(StatutEcriture.VALIDEE)));
        Map<String, String> libelles = journaux.tous(id).stream().collect(Collectors.toMap(Journal::code, Journal::libelle));
        byte[] contenu = FormatFec.exporter(lignes, libelles).getBytes(StandardCharsets.UTF_8);
        String siren = dossier.societe().siren();
        String nom = (siren != null ? siren : "000000000") + "FEC" + DateTimeFormatter.BASIC_ISO_DATE.format(exercice.fin()) + ".txt";
        return new FichierFec(nom, contenu, sha256(contenu));
    }

    static String sha256(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
