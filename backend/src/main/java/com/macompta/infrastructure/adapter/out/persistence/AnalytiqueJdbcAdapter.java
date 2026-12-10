package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.domain.model.CodeAnalytique;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
class AnalytiqueJdbcAdapter implements AnalytiqueRepository {

    private final JdbcClient jdbc;

    AnalytiqueJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void enregistrer(UUID dossierId, CodeAnalytique code) {
        jdbc.sql("""
                        insert into code_analytique (dossier_id, code, libelle, budgetaire) values (:d, :code, :libelle, :budgetaire)
                        on conflict (dossier_id, code) do update set libelle = excluded.libelle, budgetaire = excluded.budgetaire
                        """)
                .param("d", dossierId).param("code", code.code()).param("libelle", code.libelle())
                .param("budgetaire", code.budgetaire()).update();
    }

    @Override
    public void supprimer(UUID dossierId, String code) {
        jdbc.sql("delete from code_analytique where dossier_id = :d and code = :c").param("d", dossierId).param("c", code).update();
    }

    @Override
    public List<CodeAnalytique> tous(UUID dossierId) {
        return jdbc.sql("select code, libelle, budgetaire from code_analytique where dossier_id = :d order by code")
                .param("d", dossierId)
                .query((rs, n) -> new CodeAnalytique(rs.getString("code"), rs.getString("libelle"), rs.getBoolean("budgetaire")))
                .list();
    }

    @Override
    public boolean existe(UUID dossierId, String code) {
        return jdbc.sql("select exists (select 1 from code_analytique where dossier_id = :d and code = :c)")
                .param("d", dossierId).param("c", code).query(Boolean.class).single();
    }

    @Override
    public boolean estUtilise(UUID dossierId, String code) {
        return jdbc.sql("""
                        select exists (select 1 from ligne_ecriture where dossier_id = :d and analytique = :c)
                            or exists (select 1 from compte where dossier_id = :d and analytique_defaut = :c)
                        """)
                .param("d", dossierId).param("c", code).query(Boolean.class).single();
    }

    @Override
    public Map<String, BigDecimal> budgets(UUID dossierId, UUID exerciceId) {
        Map<String, BigDecimal> budgets = new LinkedHashMap<>();
        jdbc.sql("select code, montant from budget_analytique where dossier_id = :d and exercice_id = :e order by code")
                .param("d", dossierId).param("e", exerciceId)
                .query((rs, n) -> budgets.put(rs.getString("code"), rs.getBigDecimal("montant"))).list();
        return budgets;
    }

    @Override
    public void definirBudget(UUID dossierId, UUID exerciceId, String code, BigDecimal montant) {
        if (montant == null) {
            jdbc.sql("delete from budget_analytique where dossier_id = :d and exercice_id = :e and code = :c")
                    .param("d", dossierId).param("e", exerciceId).param("c", code).update();
            return;
        }
        jdbc.sql("""
                        insert into budget_analytique (dossier_id, code, exercice_id, montant) values (:d, :c, :e, :m)
                        on conflict (dossier_id, code, exercice_id) do update set montant = excluded.montant
                        """)
                .param("d", dossierId).param("c", code).param("e", exerciceId).param("m", montant).update();
    }
}
