package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.SauvegardeDossier;
import com.macompta.domain.exception.RegleMetierException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Sauvegarde d'un dossier (DOS-11) : document JSON compressé, construit par PostgreSQL, qui
 * contient toutes les lignes des tables du dossier. La restauration (DOS-12) recrée le dossier
 * sous un nouvel identifiant : chaque clé UUID est remplacée par md5(ancienne clé + nouveau
 * dossier), fonction pure qui garde les références cohérentes sans table de correspondance et
 * permet de restaurer une copie à côté de l'original.
 */
@Repository
class SauvegardeJdbcAdapter implements SauvegardeDossier {

    static final String FORMAT = "macompta-sauvegarde-1";

    /** Tables dans l'ordre des clés étrangères, avec leurs colonnes UUID à renuméroter. */
    private record Table(String nom, String filtre, List<String> cles) {
    }

    private static final List<Table> TABLES = List.of(
            new Table("dossier", "id = :d", List.of()),
            new Table("exercice", "dossier_id = :d", List.of("id")),
            new Table("journal", "dossier_id = :d", List.of()),
            new Table("mode_paiement", "dossier_id = :d", List.of()),
            new Table("code_analytique", "dossier_id = :d", List.of()),
            new Table("budget_analytique", "dossier_id = :d", List.of("exercice_id")),
            new Table("compte", "dossier_id = :d", List.of("id")),
            new Table("ecriture", "dossier_id = :d", List.of("id", "origine_id")),
            new Table("ligne_ecriture", "dossier_id = :d", List.of("id", "ecriture_id")),
            new Table("prevision_tresorerie", "dossier_id = :d", List.of("id")),
            new Table("declaration_tva", "dossier_id = :d", List.of("id", "ecriture_id")),
            new Table("archive", "dossier_id = :d", List.of("id", "exercice_id")));

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;

    SauvegardeJdbcAdapter(JdbcClient jdbc, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public byte[] exporter(UUID dossierId) {
        String tables = TABLES.stream()
                .map(t -> "'%s', (select coalesce(json_agg(t), '[]'::json) from %s t where %s)".formatted(t.nom(), t.nom(), t.filtre()))
                .collect(Collectors.joining(", "));
        String json = jdbc.sql("select json_build_object('format', '" + FORMAT + "', 'tables', json_build_object(" + tables + "))::text")
                .param("d", dossierId)
                .query(String.class)
                .single();
        return compresser(json.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void restaurer(byte[] sauvegarde, UUID nouveauDossierId, String nouvelleRaisonSociale) {
        String json = new String(decompresser(sauvegarde), StandardCharsets.UTF_8);
        transaction.executeWithoutResult(statut -> {
            try {
                String format = jdbc.sql("select cast(:json as json) ->> 'format'").param("json", json)
                        .query(String.class).optional().orElse(null);
                if (!FORMAT.equals(format)) {
                    throw new RegleMetierException("Ce fichier n'est pas une sauvegarde MaCompta");
                }
                for (Table table : TABLES) {
                    restaurer(table, json, nouveauDossierId, nouvelleRaisonSociale);
                }
            } catch (DataAccessException e) {
                throw new RegleMetierException("Sauvegarde illisible ou incompatible : " + e.getMostSpecificCause().getMessage());
            }
        });
    }

    private void restaurer(Table table, String json, UUID nouveauDossierId, String raisonSociale) {
        String temporaire = "restauration_" + table.nom();
        jdbc.sql("drop table if exists " + temporaire).update();
        jdbc.sql("create temp table " + temporaire + " (like " + table.nom() + ") on commit drop").update();
        jdbc.sql("insert into " + temporaire + " select * from json_populate_recordset(null::" + table.nom()
                        + ", cast(:json as json) -> 'tables' -> '" + table.nom() + "')")
                .param("json", json)
                .update();
        StringBuilder miseAJour = new StringBuilder("update ").append(temporaire).append(" set ");
        if (table.nom().equals("dossier")) {
            miseAJour.append("id = :n, raison_sociale = :rs, demonstration = false, cree_le = now()");
        } else {
            miseAJour.append("dossier_id = :n");
        }
        for (String cle : table.cles()) {
            miseAJour.append(", ").append(cle).append(" = cast(md5(cast(").append(cle).append(" as text) || cast(:n as text)) as uuid)");
        }
        jdbc.sql(miseAJour.toString()).param("n", nouveauDossierId).param("rs", raisonSociale).update();
        jdbc.sql("insert into " + table.nom() + " select * from " + temporaire).update();
        jdbc.sql("drop table " + temporaire).update();
    }

    private static byte[] compresser(byte[] contenu) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(sortie)) {
            gzip.write(contenu);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return sortie.toByteArray();
    }

    private static byte[] decompresser(byte[] contenu) {
        if (contenu == null || contenu.length < 2) {
            throw new RegleMetierException("Le fichier de sauvegarde est vide");
        }
        boolean gzip = (contenu[0] & 0xff) == 0x1f && (contenu[1] & 0xff) == 0x8b;
        if (!gzip) {
            return contenu;
        }
        try (GZIPInputStream entree = new GZIPInputStream(new ByteArrayInputStream(contenu))) {
            return entree.readAllBytes();
        } catch (IOException e) {
            throw new RegleMetierException("Le fichier de sauvegarde est corrompu");
        }
    }
}
