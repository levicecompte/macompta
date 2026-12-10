package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.ArchiveRepository;
import com.macompta.domain.model.ArchiveLegale;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class ArchiveJdbcAdapter implements ArchiveRepository {

    private final JdbcClient jdbc;

    ArchiveJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(UUID dossierId, ArchiveLegale archive, byte[] contenu) {
        jdbc.sql("""
                        insert into archive (id, dossier_id, exercice_id, nom, empreinte, contenu)
                        values (:id, :d, :e, :nom, :empreinte, :contenu)
                        """)
                .param("id", archive.id()).param("d", dossierId).param("e", archive.exerciceId())
                .param("nom", archive.nom()).param("empreinte", archive.empreinte()).param("contenu", contenu)
                .update();
    }

    @Override
    public List<ArchiveLegale> toutes(UUID dossierId) {
        return jdbc.sql("""
                        select id, exercice_id, nom, empreinte, octet_length(contenu) as taille, cree_le
                        from archive where dossier_id = :d order by cree_le desc
                        """)
                .param("d", dossierId).query(ArchiveJdbcAdapter::lire).list();
    }

    @Override
    public Optional<ArchiveLegale> parId(UUID dossierId, UUID archiveId) {
        return jdbc.sql("""
                        select id, exercice_id, nom, empreinte, octet_length(contenu) as taille, cree_le
                        from archive where dossier_id = :d and id = :id
                        """)
                .param("d", dossierId).param("id", archiveId).query(ArchiveJdbcAdapter::lire).optional();
    }

    @Override
    public Optional<byte[]> contenu(UUID dossierId, UUID archiveId) {
        return jdbc.sql("select contenu from archive where dossier_id = :d and id = :id")
                .param("d", dossierId).param("id", archiveId).query((rs, n) -> rs.getBytes("contenu")).optional();
    }

    private static ArchiveLegale lire(ResultSet rs, int n) throws SQLException {
        return new ArchiveLegale(Sql.uuid(rs, "id"), Sql.uuid(rs, "exercice_id"), rs.getString("nom"),
                rs.getString("empreinte"), rs.getLong("taille"), Sql.instant(rs, "cree_le"));
    }
}
