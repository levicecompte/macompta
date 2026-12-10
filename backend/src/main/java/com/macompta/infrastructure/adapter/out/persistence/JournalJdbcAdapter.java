package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.JournalRepository;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.ModePaiement;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.TypeJournal;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JournalJdbcAdapter implements JournalRepository {

    private static final String COLONNES = "code, libelle, type, contrepartie, numerotation_auto, prochaine_piece, controle_doublons";

    private final JdbcClient jdbc;

    JournalJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(UUID dossierId, Journal j) {
        jdbc.sql("""
                        insert into journal (dossier_id, code, libelle, type, contrepartie, numerotation_auto,
                            prochaine_piece, controle_doublons)
                        values (:d, :code, :libelle, :type, :contrepartie, :auto, :piece, :doublons)
                        on conflict (dossier_id, code) do update set libelle = excluded.libelle, type = excluded.type,
                            contrepartie = excluded.contrepartie, numerotation_auto = excluded.numerotation_auto,
                            prochaine_piece = excluded.prochaine_piece, controle_doublons = excluded.controle_doublons
                        """)
                .param("d", dossierId).param("code", j.code()).param("libelle", j.libelle()).param("type", j.type().name())
                .param("contrepartie", j.contrepartie() == null ? null : j.contrepartie().valeur())
                .param("auto", j.numerotationAuto()).param("piece", j.prochainePiece()).param("doublons", j.controleDoublons())
                .update();
    }

    @Override
    public void supprimer(UUID dossierId, String code) {
        jdbc.sql("delete from journal where dossier_id = :d and code = :c").param("d", dossierId).param("c", code).update();
    }

    @Override
    public Optional<Journal> parCode(UUID dossierId, String code) {
        return jdbc.sql("select " + COLONNES + " from journal where dossier_id = :d and code = :c")
                .param("d", dossierId).param("c", code).query(JournalJdbcAdapter::lire).optional();
    }

    @Override
    public List<Journal> tous(UUID dossierId) {
        return jdbc.sql("select " + COLONNES + " from journal where dossier_id = :d order by code")
                .param("d", dossierId).query(JournalJdbcAdapter::lire).list();
    }

    @Override
    public boolean estUtilise(UUID dossierId, String code) {
        return jdbc.sql("select exists (select 1 from ecriture where dossier_id = :d and journal = :c)")
                .param("d", dossierId).param("c", code).query(Boolean.class).single();
    }

    @Override
    public long reserverPiece(UUID dossierId, String code) {
        return jdbc.sql("""
                        update journal set prochaine_piece = prochaine_piece + 1
                        where dossier_id = :d and code = :c returning prochaine_piece - 1
                        """)
                .param("d", dossierId).param("c", code).query(Long.class).single();
    }

    @Override
    public void enregistrerMode(UUID dossierId, ModePaiement mode) {
        jdbc.sql("""
                        insert into mode_paiement (dossier_id, code, libelle) values (:d, :code, :libelle)
                        on conflict (dossier_id, code) do update set libelle = excluded.libelle
                        """)
                .param("d", dossierId).param("code", mode.code()).param("libelle", mode.libelle()).update();
    }

    @Override
    public void supprimerMode(UUID dossierId, String code) {
        jdbc.sql("delete from mode_paiement where dossier_id = :d and code = :c").param("d", dossierId).param("c", code).update();
    }

    @Override
    public List<ModePaiement> modes(UUID dossierId) {
        return jdbc.sql("select code, libelle from mode_paiement where dossier_id = :d order by libelle")
                .param("d", dossierId)
                .query((rs, n) -> new ModePaiement(rs.getString("code"), rs.getString("libelle"))).list();
    }

    private static Journal lire(java.sql.ResultSet rs, int ligne) throws java.sql.SQLException {
        return new Journal(rs.getString("code"), rs.getString("libelle"), TypeJournal.valueOf(rs.getString("type")),
                NumeroCompte.optionnel(rs.getString("contrepartie")), rs.getBoolean("numerotation_auto"),
                rs.getLong("prochaine_piece"), rs.getBoolean("controle_doublons"));
    }
}
