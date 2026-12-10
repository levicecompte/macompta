package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.DeclarationTvaRepository;
import com.macompta.domain.model.DeclarationTva;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class DeclarationTvaJdbcAdapter implements DeclarationTvaRepository {

    private static final String COLONNES = """
            id, type, debut, fin, tva_collectee, tva_deductible, credit_anterieur, tva_due, credit_a_reporter, detail,
            ecriture_id, cree_le
            """;

    private final JdbcClient jdbc;

    DeclarationTvaJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(UUID dossierId, DeclarationTva d) {
        jdbc.sql("""
                        insert into declaration_tva (id, dossier_id, type, debut, fin, tva_collectee, tva_deductible,
                            credit_anterieur, tva_due, credit_a_reporter, detail, ecriture_id)
                        values (:id, :d, :type, :debut, :fin, :collectee, :deductible, :anterieur, :due, :credit, :detail, :ecriture)
                        """)
                .param("id", d.id()).param("d", dossierId).param("type", d.type().name()).param("debut", d.debut())
                .param("fin", d.fin()).param("collectee", d.tvaCollectee()).param("deductible", d.tvaDeductible())
                .param("anterieur", d.creditAnterieur()).param("due", d.tvaDue()).param("credit", d.creditAReporter())
                .param("detail", d.detail()).param("ecriture", d.ecritureId())
                .update();
    }

    @Override
    public void rattacherEcriture(UUID dossierId, UUID declarationId, UUID ecritureId) {
        jdbc.sql("update declaration_tva set ecriture_id = :e where dossier_id = :d and id = :id")
                .param("e", ecritureId).param("d", dossierId).param("id", declarationId).update();
    }

    @Override
    public void supprimer(UUID dossierId, UUID declarationId) {
        jdbc.sql("delete from declaration_tva where dossier_id = :d and id = :id")
                .param("d", dossierId).param("id", declarationId).update();
    }

    @Override
    public Optional<DeclarationTva> parId(UUID dossierId, UUID declarationId) {
        return jdbc.sql("select " + COLONNES + " from declaration_tva where dossier_id = :d and id = :id")
                .param("d", dossierId).param("id", declarationId).query(DeclarationTvaJdbcAdapter::lire).optional();
    }

    @Override
    public List<DeclarationTva> toutes(UUID dossierId) {
        return jdbc.sql("select " + COLONNES + " from declaration_tva where dossier_id = :d order by fin desc, cree_le desc")
                .param("d", dossierId).query(DeclarationTvaJdbcAdapter::lire).list();
    }

    private static DeclarationTva lire(ResultSet rs, int n) throws SQLException {
        return new DeclarationTva(Sql.uuid(rs, "id"), DeclarationTva.Type.valueOf(rs.getString("type")), Sql.date(rs, "debut"),
                Sql.date(rs, "fin"), rs.getBigDecimal("tva_collectee"), rs.getBigDecimal("tva_deductible"),
                rs.getBigDecimal("credit_anterieur"), rs.getBigDecimal("tva_due"), rs.getBigDecimal("credit_a_reporter"),
                rs.getString("detail"), Sql.uuid(rs, "ecriture_id"), Sql.instant(rs, "cree_le"));
    }
}
