package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.TresorerieRepository;
import com.macompta.domain.model.PrevisionTresorerie;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
class TresorerieJdbcAdapter implements TresorerieRepository {

    private final JdbcClient jdbc;

    TresorerieJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(UUID dossierId, PrevisionTresorerie p) {
        jdbc.sql("""
                        insert into prevision_tresorerie (id, dossier_id, mois, libelle, montant) values (:id, :d, :mois, :libelle, :montant)
                        on conflict (id) do update set mois = excluded.mois, libelle = excluded.libelle, montant = excluded.montant
                        """)
                .param("id", p.id()).param("d", dossierId).param("mois", p.mois()).param("libelle", p.libelle())
                .param("montant", p.montant()).update();
    }

    @Override
    public void supprimer(UUID dossierId, UUID previsionId) {
        jdbc.sql("delete from prevision_tresorerie where dossier_id = :d and id = :id")
                .param("d", dossierId).param("id", previsionId).update();
    }

    @Override
    public void supprimerToutes(UUID dossierId) {
        jdbc.sql("delete from prevision_tresorerie where dossier_id = :d").param("d", dossierId).update();
    }

    @Override
    public List<PrevisionTresorerie> toutes(UUID dossierId) {
        return jdbc.sql("select id, mois, libelle, montant from prevision_tresorerie where dossier_id = :d order by mois, libelle")
                .param("d", dossierId)
                .query((rs, n) -> new PrevisionTresorerie(Sql.uuid(rs, "id"), Sql.date(rs, "mois"), rs.getString("libelle"),
                        rs.getBigDecimal("montant")))
                .list();
    }
}
